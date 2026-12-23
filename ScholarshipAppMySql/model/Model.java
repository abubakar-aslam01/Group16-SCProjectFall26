package model;

import java.io.File;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * THE MODEL (the "M" of MVC).
 *
 * One class that owns ALL the data and ALL the business rules of the Scholarship Management System:
 *   1. the database (MySQL: connection, tables, SQL)
 *   2. the users and login
 *   3. programs, scholarships and advertisements
 *   4. applications, eligibility rules and review
 *
 * The Model knows nothing about screens. Views never call the Model directly:
 * they ask the Controller, and the Controller calls the Model.
 * When the data changes, the Model tells everybody who is listening (Observer pattern),
 * so the open screens can refresh themselves.
 */
public class Model {

    // =====================================================================
    //  Small data holder classes (what the Model hands out)
    // =====================================================================

    /** The logged-in user (and, for a student, the student record). */
    public static class User {
        public int id;
        public String username, email, role;
        public boolean active;
        public int studentId, programId;                 // students only
        public String rollNo, fullName, programName;     // students only
        public double cgpa;                              // students only

        public boolean isStudent() { return "Student".equals(role); }
        public boolean isAdmin() { return "Administration".equals(role); }
    }

    public static class Scholarship {
        public int id, programId;
        public String name, category, description, criteria, deadline, status, programCode;
        public double amount;
        public Double minCgpa, maxIncome;

        public boolean isNeed() { return "Need".equals(category); }
    }

    /** Answer of the Model to a request: field errors (key = field name, "_" = general) or a success message. */
    public static class Result {
        public final Map<String, String> errors = new LinkedHashMap<>();
        public String message;
        public long id;

        void error(String field, String text) { errors.putIfAbsent(field, text); }
        public boolean ok() { return errors.isEmpty(); }
    }

    public static final String[] DOC_TYPES = {"Income Proof", "Transcript", "Other"};
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // =====================================================================
    //  State
    // =====================================================================
    private Connection con;
    private User currentUser;                                              // who is logged in
    private final Map<String, int[]> failedLogins = new HashMap<>();       // username -> {attempts}
    private final Map<String, Long> lockedUntil = new HashMap<>();
    private final LinkedList<String> sqlLog = new LinkedList<>();          // for the Database Viewer
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>(); // Observer: who wants to know about changes

    public Model() {
        createTables();
        if (!exists("SELECT 1 FROM users")) seed();
    }

    // =====================================================================
    //  OBSERVER: the Model tells the views when data changed
    // =====================================================================
    public void addChangeListener(Runnable r) { listeners.add(r); }
    public void removeChangeListener(Runnable r) { listeners.remove(r); }
    private void fireChanged() { for (Runnable r : listeners) r.run(); }

    // =====================================================================
    //  1. DATABASE (JDBC + MySQL)
    // =====================================================================
    // ----- MySQL settings (these are the XAMPP defaults) -----
    private static final String DB_SERVER = "localhost:3306";
    private static final String DB_NAME = System.getProperty("db.name", "scholarship_db");
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "";

    private Connection connection() {
        try {
            if (con == null || con.isClosed()) {
                con = DriverManager.getConnection("jdbc:mariadb://" + DB_SERVER + "/" + DB_NAME
                        + "?createDatabaseIfNotExist=true", DB_USER, DB_PASSWORD);
            }
            return con;
        } catch (SQLException e) {
            throw new RuntimeException("Cannot connect to MySQL. Start MySQL in the XAMPP Control Panel.\n" + e.getMessage(), e);
        }
    }

    private void log(String sql, Object[] p) {
        if (sql.startsWith("SELECT * FROM") || sql.startsWith("SHOW") || sql.contains("information_schema")) return;
        String t = new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date());
        sqlLog.add(t + "  " + sql.replaceAll("\\s+", " ") + (p.length == 0 ? "" : "   " + Arrays.toString(p).replaceAll("[0-9a-f]{64}", "<hash>")));
        while (sqlLog.size() > 60) sqlLog.removeFirst();
    }

    /** Runs a SELECT. Every row is an Object[]. */
    private List<Object[]> query(String sql, Object... p) {
        log(sql, p);
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            for (int i = 0; i < p.length; i++) ps.setObject(i + 1, p[i]);
            try (ResultSet rs = ps.executeQuery()) {
                int n = rs.getMetaData().getColumnCount();
                List<Object[]> rows = new ArrayList<>();
                while (rs.next()) {
                    Object[] r = new Object[n];
                    for (int i = 0; i < n; i++) r[i] = value(rs, i + 1);
                    rows.add(r);
                }
                return rows;
            }
        } catch (SQLException e) { throw new RuntimeException("Database error: " + e.getMessage(), e); }
    }

    /** Gives dates as text and decimals as Double, which is what the rest of the Model expects. */
    private static Object value(ResultSet rs, int i) throws SQLException {
        int type = rs.getMetaData().getColumnType(i);
        if (type == Types.DATE) return rs.getString(i);
        if (type == Types.TIMESTAMP) { String t = rs.getString(i); return t == null ? null : t.substring(0, 16); }
        Object v = rs.getObject(i);
        return v instanceof java.math.BigDecimal ? (Object) ((java.math.BigDecimal) v).doubleValue() : v;
    }

    private Object[] one(String sql, Object... p) {
        List<Object[]> r = query(sql, p);
        return r.isEmpty() ? null : r.get(0);
    }

    private boolean exists(String sql, Object... p) { return !query(sql, p).isEmpty(); }

    /** INSERT / UPDATE. For INSERT it returns the new id, otherwise the number of rows changed. */
    private long update(String sql, Object... p) {
        if (!sql.startsWith("CREATE TABLE")) log(sql, p);
        try (PreparedStatement ps = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < p.length; i++) ps.setObject(i + 1, p[i]);
            int n = ps.executeUpdate();
            long result = n;
            if (sql.trim().toUpperCase().startsWith("INSERT")) {
                try (ResultSet k = ps.getGeneratedKeys()) { if (k.next()) result = k.getLong(1); }
            }
            if (inTransaction == 0 && !sql.startsWith("CREATE TABLE")) fireChanged();
            return result;
        } catch (SQLException e) { throw new RuntimeException("Database error: " + e.getMessage(), e); }
    }

    private int inTransaction = 0;
    private void begin()    { try { connection().setAutoCommit(false); inTransaction++; } catch (SQLException e) { throw new RuntimeException(e); } }
    private void commit()   { try { connection().commit(); connection().setAutoCommit(true); inTransaction--; } catch (SQLException e) { throw new RuntimeException(e); } fireChanged(); }
    private void rollback() { try { connection().rollback(); connection().setAutoCommit(true); inTransaction--; } catch (SQLException e) { throw new RuntimeException(e); } }

    private static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    /** The 8 tables. Created automatically on the first run. */
    private void createTables() {
        String[] tables = {
            "CREATE TABLE IF NOT EXISTS users (" +
            " user_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " username VARCHAR(30) NOT NULL UNIQUE," +
            " email VARCHAR(100) NOT NULL UNIQUE," +
            " password_hash VARCHAR(64) NOT NULL," +
            " role VARCHAR(20) NOT NULL CHECK (role IN ('Student','Administration'))," +
            " is_active INTEGER NOT NULL DEFAULT 1)",

            "CREATE TABLE IF NOT EXISTS program (" +
            " program_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " program_code VARCHAR(10) NOT NULL UNIQUE," +
            " program_name VARCHAR(100) NOT NULL UNIQUE," +
            " is_active INTEGER NOT NULL DEFAULT 1)",

            "CREATE TABLE IF NOT EXISTS student (" +
            " student_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " user_id INTEGER NOT NULL UNIQUE," +
            " roll_no VARCHAR(20) NOT NULL UNIQUE," +
            " full_name VARCHAR(100) NOT NULL," +
            " cgpa DECIMAL(3,2) NOT NULL CHECK (cgpa BETWEEN 0 AND 4)," +
            " program_id INTEGER NOT NULL, FOREIGN KEY (user_id) REFERENCES users(user_id), FOREIGN KEY (program_id) REFERENCES program(program_id))",

            "CREATE TABLE IF NOT EXISTS scholarship (" +
            " scholarship_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " name VARCHAR(100) NOT NULL," +
            " category VARCHAR(10) NOT NULL CHECK (category IN ('Need','Merit'))," +
            " program_id INTEGER NOT NULL," +
            " amount DECIMAL(10,2) NOT NULL CHECK (amount > 0)," +
            " description VARCHAR(500)," +
            " eligibility_criteria VARCHAR(500) NOT NULL," +
            " min_cgpa DECIMAL(3,2) CHECK (min_cgpa BETWEEN 0 AND 4)," +
            " max_family_income DECIMAL(12,2) CHECK (max_family_income >= 0)," +
            " deadline DATE NOT NULL," +
            " status VARCHAR(10) NOT NULL DEFAULT 'Draft' CHECK (status IN ('Draft','Open','Closed')), FOREIGN KEY (program_id) REFERENCES program(program_id))",

            "CREATE TABLE IF NOT EXISTS advertisement (" +
            " ad_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " scholarship_id INTEGER NOT NULL," +
            " publish_date DATE NOT NULL," +
            " end_date DATE NOT NULL," +
            " CHECK (end_date >= publish_date), FOREIGN KEY (scholarship_id) REFERENCES scholarship(scholarship_id))",

            "CREATE TABLE IF NOT EXISTS application (" +
            " application_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " student_id INTEGER NOT NULL," +
            " scholarship_id INTEGER NOT NULL," +
            " family_income DECIMAL(12,2) CHECK (family_income >= 0)," +
            " cgpa_at_apply DECIMAL(3,2) NOT NULL," +
            " applied_on DATETIME NOT NULL," +
            " status VARCHAR(15) NOT NULL DEFAULT 'Pending' CHECK (status IN ('Pending','Under Review','Approved','Rejected'))," +
            " remarks VARCHAR(255)," +
            " UNIQUE (student_id, scholarship_id), FOREIGN KEY (student_id) REFERENCES student(student_id), FOREIGN KEY (scholarship_id) REFERENCES scholarship(scholarship_id))",

            "CREATE TABLE IF NOT EXISTS supporting_document (" +
            " doc_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " application_id INTEGER NOT NULL," +
            " file_name VARCHAR(150) NOT NULL," +
            " doc_type VARCHAR(15) NOT NULL CHECK (doc_type IN ('Income Proof','Transcript','Other'))," +
            " file_size_kb INTEGER NOT NULL CHECK (file_size_kb BETWEEN 1 AND 5120), FOREIGN KEY (application_id) REFERENCES application(application_id))",

            "CREATE TABLE IF NOT EXISTS application_history (" +
            " history_id INTEGER PRIMARY KEY AUTO_INCREMENT," +
            " application_id INTEGER NOT NULL," +
            " old_status VARCHAR(15)," +
            " new_status VARCHAR(15) NOT NULL," +
            " changed_by VARCHAR(30) NOT NULL," +
            " changed_on DATETIME NOT NULL," +
            " remarks VARCHAR(255), FOREIGN KEY (application_id) REFERENCES application(application_id))"
        };
        for (String t : tables) update(t);
    }

    /** Sample data so the program can be tried at once. */
    private void seed() {
        LocalDate today = LocalDate.now();
        update("INSERT INTO program(program_code, program_name) VALUES ('BS','Bachelor of Science')");
        update("INSERT INTO program(program_code, program_name) VALUES ('MS','Master of Science')");
        update("INSERT INTO users(username,email,password_hash,role) VALUES ('admin','admin@univ.edu',?, 'Administration')", hash("admin12345"));
        long u1 = update("INSERT INTO users(username,email,password_hash,role) VALUES ('student.one','one@univ.edu',?, 'Student')", hash("student123"));
        long u2 = update("INSERT INTO users(username,email,password_hash,role) VALUES ('student.two','two@univ.edu',?, 'Student')", hash("student123"));
        update("INSERT INTO student(user_id,roll_no,full_name,cgpa,program_id) VALUES (?, '20-0001','Student One',3.40,1)", u1);
        update("INSERT INTO student(user_id,roll_no,full_name,cgpa,program_id) VALUES (?, '20-0002','Student Two',3.80,1)", u2);
        long s1 = update("INSERT INTO scholarship(name,category,program_id,amount,description,eligibility_criteria,max_family_income,deadline,status) " +
                "VALUES ('Need Support Grant','Need',1,50000,'Help for students with low family income','Family income must be 60000 or less per month',60000,?, 'Open')", today.plusDays(30).toString());
        long s2 = update("INSERT INTO scholarship(name,category,program_id,amount,description,eligibility_criteria,min_cgpa,deadline,status) " +
                "VALUES ('Merit Award','Merit',1,80000,'Award for high achievers','Student must have CGPA of 3.50 or more',3.5,?, 'Open')", today.plusDays(35).toString());
        update("INSERT INTO scholarship(name,category,program_id,amount,eligibility_criteria,max_family_income,deadline,status) " +
                "VALUES ('Draft Grant','Need',1,20000,'Family income must be 40000 or less',40000,?, 'Draft')", today.plusDays(60).toString());
        update("INSERT INTO advertisement(scholarship_id,publish_date,end_date) VALUES (?,?,?)", s1, today.toString(), today.plusDays(30).toString());
        update("INSERT INTO advertisement(scholarship_id,publish_date,end_date) VALUES (?,?,?)", s2, today.toString(), today.plusDays(35).toString());
    }

    // ----- read-only helpers for the Database Viewer screen -----
    public List<String> tableNames() {
        List<String> l = new ArrayList<>();
        for (Object[] r : query("SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name")) l.add((String) r[0]);
        return l;
    }
    public List<String> columnNames(String table) {
        List<String> l = new ArrayList<>();
        if (!tableNames().contains(table)) return l;
        for (Object[] r : query("SELECT column_name FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? ORDER BY ordinal_position", table)) l.add((String) r[0]);
        return l;
    }
    public List<Object[]> tableRows(String table) {
        return tableNames().contains(table) ? query("SELECT * FROM " + table) : new ArrayList<>();
    }
    public String createSqlOf(String table) {
        if (!tableNames().contains(table)) return "";
        return (String) one("SHOW CREATE TABLE " + table)[1];
    }
    public List<String> getSqlLog() { return new ArrayList<>(sqlLog); }

    // =====================================================================
    //  Input checking helpers (small, used by the rules below)
    // =====================================================================
    private static String required(String v, String what) { return (v == null || v.trim().isEmpty()) ? what + " is required." : null; }
    private static String maxLen(String v, int max, String what) { return (v != null && v.length() > max) ? what + " can be at most " + max + " characters." : null; }
    /** A number with at most 2 decimals, or null if the text is not valid. */
    private static BigDecimal money(String v) {
        try {
            BigDecimal b = new BigDecimal(v.trim());
            return (b.scale() > 2 || b.abs().compareTo(new BigDecimal("99999999.99")) > 0) ? null : b;
        } catch (Exception e) { return null; }
    }
    private static boolean isEmail(String v) { return v.matches("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"); }
    private static boolean isUsername(String v) { return v.matches("[A-Za-z0-9._]+"); }
    private static boolean isName(String v) { return v.matches("[A-Za-z .'-]+"); }
    public static String today() { return LocalDate.now().toString(); }

    // =====================================================================
    //  2. USERS: login and Manage Users
    // =====================================================================
    public User getCurrentUser() { return currentUser; }
    public void logout() { currentUser = null; }

    /** Use case: Login. */
    public Result login(String username, String password) {
        Result r = new Result();
        String e = required(username, "Username");
        if (e != null) r.error("username", e);
        e = required(password, "Password");
        if (e != null) r.error("password", e);
        if (!r.ok()) return r;

        String key = username.trim().toLowerCase();
        Long until = lockedUntil.get(key);
        if (until != null && until > System.currentTimeMillis()) {
            r.error("_", "Too many wrong attempts. Try again after " + ((until - System.currentTimeMillis()) / 1000 + 1) + " seconds.");
            return r;
        }
        Object[] row = one("SELECT user_id, username, email, role, is_active, password_hash FROM users WHERE username = ?", username.trim());
        if (row == null || !hash(password).equals(row[5])) {
            int[] c = failedLogins.computeIfAbsent(key, k -> new int[1]);
            c[0]++;
            if (c[0] >= 3) { lockedUntil.put(key, System.currentTimeMillis() + 30000); c[0] = 0;
                r.error("_", "Username or password is incorrect. The account is locked for 30 seconds."); }
            else r.error("_", "Username or password is incorrect. " + (3 - c[0]) + " attempts left.");
            r.error("password", "Check your password and try again.");
            return r;
        }
        if (((Number) row[4]).intValue() == 0) { r.error("_", "This account is disabled. Please contact the administration."); return r; }
        failedLogins.remove(key);

        User u = new User();
        u.id = ((Number) row[0]).intValue();
        u.username = (String) row[1];
        u.email = (String) row[2];
        u.role = (String) row[3];
        u.active = true;
        if (u.isStudent()) {
            Object[] s = one("SELECT s.student_id, s.roll_no, s.full_name, s.cgpa, s.program_id, p.program_name " +
                    "FROM student s JOIN program p ON p.program_id = s.program_id WHERE s.user_id = ?", u.id);
            u.studentId = ((Number) s[0]).intValue();
            u.rollNo = (String) s[1];
            u.fullName = (String) s[2];
            u.cgpa = ((Number) s[3]).doubleValue();
            u.programId = ((Number) s[4]).intValue();
            u.programName = (String) s[5];
        }
        currentUser = u;
        r.message = "Welcome " + u.username;
        return r;
    }

    /** rows: user_id, username, email, role, roll_no, active */
    public List<Object[]> listUsers(String search) {
        String s = "%" + (search == null ? "" : search.trim()) + "%";
        return query("SELECT u.user_id, u.username, u.email, u.role, IFNULL(st.roll_no,'-'), CASE u.is_active WHEN 1 THEN 'Yes' ELSE 'No' END " +
                "FROM users u LEFT JOIN student st ON st.user_id = u.user_id " +
                "WHERE u.username LIKE ? OR st.roll_no LIKE ? ORDER BY u.username", s, s);
    }

    /** Returns: username, email, role, roll_no, full_name, program_id, cgpa, is_active (or null). */
    public Object[] getUser(int userId) {
        return one("SELECT u.username, u.email, u.role, st.roll_no, st.full_name, st.program_id, st.cgpa, u.is_active " +
                "FROM users u LEFT JOIN student st ON st.user_id = u.user_id WHERE u.user_id = ?", userId);
    }

    /** Use case: Manage Users. userId = null for a new user. */
    public Result saveUser(Integer userId, String username, String email, String password, String role,
                           String rollNo, String fullName, Integer programId, String cgpaText, boolean active) {
        Result r = new Result();
        int me = userId == null ? -1 : userId;
        username = username == null ? "" : username.trim();
        email = email == null ? "" : email.trim();

        String e = required(username, "Username");
        if (e == null) e = maxLen(username, 30, "Username");
        if (e == null && !isUsername(username)) e = "Use letters, digits, dot or underscore only.";
        if (e == null && exists("SELECT 1 FROM users WHERE username = ? AND user_id <> ?", username, me)) e = "This username is already used.";
        if (e != null) r.error("username", e);

        e = required(email, "Email");
        if (e == null) e = maxLen(email, 100, "Email");
        if (e == null && !isEmail(email)) e = "Enter a valid email like name@domain.";
        if (e == null && exists("SELECT 1 FROM users WHERE email = ? AND user_id <> ?", email, me)) e = "This email is already used.";
        if (e != null) r.error("email", e);

        if (role == null) r.error("role", "Select a role.");
        if (userId == null || (password != null && !password.isEmpty())) {
            if (password == null || password.length() < 8 || password.length() > 64) r.error("password", "Password must be 8 to 64 characters.");
        }

        double cgpa = 0;
        boolean student = "Student".equals(role);
        if (student) {
            rollNo = rollNo == null ? "" : rollNo.trim();
            fullName = fullName == null ? "" : fullName.trim();
            e = required(rollNo, "Roll no");
            if (e == null) e = maxLen(rollNo, 20, "Roll no");
            if (e == null && exists("SELECT 1 FROM student WHERE roll_no = ? AND user_id <> ?", rollNo, me)) e = "This roll no already exists.";
            if (e != null) r.error("rollNo", e);
            e = required(fullName, "Full name");
            if (e == null) e = maxLen(fullName, 100, "Full name");
            if (e == null && !isName(fullName)) e = "Full name can have letters and spaces only.";
            if (e != null) r.error("fullName", e);
            if (programId == null) r.error("program", "Select a program.");
            BigDecimal c = cgpaText == null ? null : money(cgpaText);
            if (c == null || c.doubleValue() < 0 || c.doubleValue() > 4) r.error("cgpa", "CGPA must be between 0.00 and 4.00.");
            else cgpa = c.doubleValue();
        }
        if (!r.ok()) return r;

        begin();
        try {
            long id;
            if (userId == null) {
                id = update("INSERT INTO users(username,email,password_hash,role,is_active) VALUES (?,?,?,?,?)",
                        username, email, hash(password), role, active ? 1 : 0);
                if (student) update("INSERT INTO student(user_id,roll_no,full_name,cgpa,program_id) VALUES (?,?,?,?,?)", id, rollNo, fullName, cgpa, programId);
            } else {
                id = userId;
                update("UPDATE users SET username=?, email=?, is_active=? WHERE user_id=?", username, email, active ? 1 : 0, id);
                if (password != null && !password.isEmpty()) update("UPDATE users SET password_hash=? WHERE user_id=?", hash(password), id);
                if (student) update("UPDATE student SET roll_no=?, full_name=?, cgpa=?, program_id=? WHERE user_id=?", rollNo, fullName, cgpa, programId, id);
            }
            commit();
            r.id = id;
            r.message = "User saved.";
        } catch (RuntimeException ex) {
            rollback();
            r.error("_", ex.getMessage());
        }
        return r;
    }

    /** BR8: users are disabled, never deleted. */
    public Result setUserActive(int userId, boolean active) {
        Result r = new Result();
        if (currentUser != null && currentUser.id == userId && !active) { r.error("_", "You cannot disable your own account."); return r; }
        update("UPDATE users SET is_active=? WHERE user_id=?", active ? 1 : 0, userId);
        r.message = active ? "User enabled." : "User disabled.";
        return r;
    }

    // =====================================================================
    //  3a. PROGRAMS: Manage Programs
    // =====================================================================
    /** rows: program_id, code, name, active (Yes/No) */
    public List<Object[]> listPrograms() {
        return query("SELECT program_id, program_code, program_name, CASE is_active WHEN 1 THEN 'Yes' ELSE 'No' END FROM program ORDER BY program_code");
    }

    /** Only active programs (for dropdowns): program_id, program_code, program_name */
    public List<Object[]> listActivePrograms() {
        return query("SELECT program_id, program_code, program_name FROM program WHERE is_active = 1 ORDER BY program_code");
    }

    public Result saveProgram(Integer id, String code, String name, boolean active) {
        Result r = new Result();
        code = code == null ? "" : code.trim();
        name = name == null ? "" : name.trim();
        int me = id == null ? -1 : id;
        String e = required(code, "Program code");
        if (e == null) e = maxLen(code, 10, "Program code");
        if (e == null && exists("SELECT 1 FROM program WHERE program_code = ? AND program_id <> ?", code, me)) e = "This code already exists.";
        if (e != null) r.error("code", e);
        e = required(name, "Program name");
        if (e == null) e = maxLen(name, 100, "Program name");
        if (e == null && exists("SELECT 1 FROM program WHERE program_name = ? AND program_id <> ?", name, me)) e = "This name already exists.";
        if (e != null) r.error("name", e);
        if (!r.ok()) return r;
        if (id == null) r.id = update("INSERT INTO program(program_code, program_name, is_active) VALUES (?,?,?)", code, name, active ? 1 : 0);
        else { update("UPDATE program SET program_code=?, program_name=?, is_active=? WHERE program_id=?", code, name, active ? 1 : 0, id); r.id = id; }
        r.message = "Program saved.";
        return r;
    }

    // =====================================================================
    //  3b. SCHOLARSHIPS: Manage, Advertise, View Available, View Details
    // =====================================================================
    private static final String SCH_COLS = "s.scholarship_id, s.name, s.category, s.program_id, s.amount, s.description, " +
            "s.eligibility_criteria, s.min_cgpa, s.max_family_income, s.deadline, s.status, p.program_code ";
    private static final String SCH_FROM = "FROM scholarship s JOIN program p ON p.program_id = s.program_id ";

    private Scholarship scholarshipFrom(Object[] r) {
        Scholarship s = new Scholarship();
        s.id = ((Number) r[0]).intValue();
        s.name = (String) r[1];
        s.category = (String) r[2];
        s.programId = ((Number) r[3]).intValue();
        s.amount = ((Number) r[4]).doubleValue();
        s.description = r[5] == null ? "" : (String) r[5];
        s.criteria = (String) r[6];
        s.minCgpa = r[7] == null ? null : ((Number) r[7]).doubleValue();
        s.maxIncome = r[8] == null ? null : ((Number) r[8]).doubleValue();
        s.deadline = (String) r[9];
        s.status = (String) r[10];
        s.programCode = (String) r[11];
        return s;
    }

    /** Use case: View Scholarship Details. */
    public Scholarship getScholarship(int id) {
        Object[] r = one("SELECT " + SCH_COLS + SCH_FROM + "WHERE s.scholarship_id = ?", id);
        return r == null ? null : scholarshipFrom(r);
    }

    public List<Scholarship> listScholarships() {
        List<Scholarship> l = new ArrayList<>();
        for (Object[] r : query("SELECT " + SCH_COLS + SCH_FROM + "ORDER BY s.scholarship_id")) l.add(scholarshipFrom(r));
        return l;
    }

    public List<Scholarship> listDraftScholarships() {
        List<Scholarship> l = new ArrayList<>();
        for (Object[] r : query("SELECT " + SCH_COLS + SCH_FROM + "WHERE s.status = 'Draft' ORDER BY s.name")) l.add(scholarshipFrom(r));
        return l;
    }

    /** Use case: View Available Scholarships (BR2: own program, BR3: open + before deadline + active advertisement). */
    public List<Scholarship> listAvailableScholarships(int programId, String search, String category) {
        String t = today();
        String sql = "SELECT " + SCH_COLS + SCH_FROM + "WHERE s.status = 'Open' AND s.program_id = ? AND s.deadline >= ? " +
                "AND EXISTS (SELECT 1 FROM advertisement a WHERE a.scholarship_id = s.scholarship_id AND a.publish_date <= ? AND a.end_date >= ?) " +
                "AND s.name LIKE ? ";
        List<Object> p = new ArrayList<>(Arrays.asList(programId, t, t, t, "%" + (search == null ? "" : search.trim()) + "%"));
        if (category != null && !category.equals("All")) { sql += "AND s.category = ? "; p.add(category); }
        List<Scholarship> l = new ArrayList<>();
        for (Object[] r : query(sql + "ORDER BY s.deadline", p.toArray())) l.add(scholarshipFrom(r));
        return l;
    }

    /** Use case: Manage Scholarships. id = null for a new scholarship (it starts as Draft). */
    public Result saveScholarship(Integer id, String name, String category, Integer programId, String amountText, String deadline,
                                  String minCgpaText, String maxIncomeText, String criteria, String description) {
        Result r = new Result();
        name = name == null ? "" : name.trim();
        criteria = criteria == null ? "" : criteria.trim();
        description = description == null ? "" : description.trim();

        String e = required(name, "Scholarship name");
        if (e == null) e = maxLen(name, 100, "Scholarship name");
        if (e != null) r.error("name", e);
        if (category == null) r.error("category", "Select a category.");
        if (programId == null) r.error("program", "Select a program.");

        BigDecimal amount = amountText == null ? null : money(amountText);
        if (amount == null || amount.signum() <= 0) r.error("amount", "Amount must be more than 0 (up to 2 decimals).");

        Scholarship old = id == null ? null : getScholarship(id);
        boolean closed = old != null && "Closed".equals(old.status);
        if (deadline == null || deadline.compareTo(today()) < 0) {
            if (!closed) r.error("deadline", "Deadline cannot be in the past.");
        }

        BigDecimal minCgpa = null, maxIncome = null;
        if ("Merit".equals(category)) {
            minCgpa = minCgpaText == null ? null : money(minCgpaText);
            if (minCgpa == null || minCgpa.doubleValue() < 0 || minCgpa.doubleValue() > 4) r.error("minCgpa", "Enter a minimum CGPA between 0.00 and 4.00.");
        } else if ("Need".equals(category)) {
            maxIncome = maxIncomeText == null ? null : money(maxIncomeText);
            if (maxIncome == null || maxIncome.signum() < 0) r.error("maxIncome", "Maximum family income must be 0 or more.");
        }
        e = required(criteria, "Eligibility criteria");
        if (e == null) e = maxLen(criteria, 500, "Eligibility criteria");
        if (e != null) r.error("criteria", e);
        e = maxLen(description, 500, "Description");
        if (e != null) r.error("description", e);
        if (!r.ok()) return r;

        if (id == null) {
            r.id = update("INSERT INTO scholarship(name,category,program_id,amount,description,eligibility_criteria,min_cgpa,max_family_income,deadline,status) " +
                    "VALUES (?,?,?,?,?,?,?,?,?, 'Draft')", name, category, programId, amount.doubleValue(), description, criteria,
                    minCgpa == null ? null : minCgpa.doubleValue(), maxIncome == null ? null : maxIncome.doubleValue(), deadline);
        } else {
            update("UPDATE scholarship SET name=?, category=?, program_id=?, amount=?, description=?, eligibility_criteria=?, min_cgpa=?, max_family_income=?, deadline=? WHERE scholarship_id=?",
                    name, category, programId, amount.doubleValue(), description, criteria,
                    minCgpa == null ? null : minCgpa.doubleValue(), maxIncome == null ? null : maxIncome.doubleValue(), deadline, id);
            r.id = id;
        }
        r.message = "Scholarship saved (status: " + (id == null ? "Draft" : old.status) + ").";
        return r;
    }

    public Result closeScholarship(int id) {
        Result r = new Result();
        Scholarship s = getScholarship(id);
        if (s == null) { r.error("_", "Scholarship not found."); return r; }
        if ("Closed".equals(s.status)) { r.error("_", "This scholarship is already closed."); return r; }
        update("UPDATE scholarship SET status='Closed' WHERE scholarship_id=?", id);
        r.message = "Scholarship closed.";
        return r;
    }

    /** Use case: Advertise Scholarships. Adds an advertisement and sets the scholarship to Open. */
    public Result advertise(Integer scholarshipId, String publish, String end) {
        Result r = new Result();
        Scholarship s = scholarshipId == null ? null : getScholarship(scholarshipId);
        if (s == null) { r.error("scholarship", "Select a scholarship."); return r; }
        if (!"Draft".equals(s.status)) { r.error("scholarship", "Only a Draft scholarship can be advertised."); return r; }
        if (publish.compareTo(today()) < 0) r.error("publish", "Publish date cannot be in the past.");
        if (end.compareTo(publish) < 0) r.error("end", "End date must not be before the publish date.");
        else if (end.compareTo(s.deadline) > 0) r.error("end", "End date must not be after the scholarship deadline (" + s.deadline + ").");
        if (!r.ok()) return r;
        begin();
        try {
            update("INSERT INTO advertisement(scholarship_id,publish_date,end_date) VALUES (?,?,?)", scholarshipId, publish, end);
            update("UPDATE scholarship SET status='Open' WHERE scholarship_id=?", scholarshipId);
            commit();
        } catch (RuntimeException ex) { rollback(); r.error("_", ex.getMessage()); return r; }
        r.message = "'" + s.name + "' is advertised and now Open for students.";
        return r;
    }

    // =====================================================================
    //  4a. ELIGIBILITY RULES (included use cases)
    //      "Check Student Eligibility" and "Enforce One-Scholarship Restriction"
    // =====================================================================
    /** BR1 */
    public boolean hasApprovedScholarship(int studentId) {
        return exists("SELECT 1 FROM application WHERE student_id = ? AND status = 'Approved'", studentId);
    }
    /** BR4 */
    public boolean hasApplied(int studentId, int scholarshipId) {
        return exists("SELECT 1 FROM application WHERE student_id = ? AND scholarship_id = ?", studentId, scholarshipId);
    }

    /** Returns the first broken rule as a message, or null if the student is eligible. */
    private String checkEligibility(User st, Scholarship s, Double income) {
        String t = today();
        // BR3: open, before the deadline, advertised today
        if (!"Open".equals(s.status)) return "This scholarship is not open for applications.";
        if (s.deadline.compareTo(t) < 0) return "Applications for this scholarship closed on " + s.deadline + ".";
        if (!exists("SELECT 1 FROM advertisement WHERE scholarship_id=? AND publish_date<=? AND end_date>=?", s.id, t, t))
            return "This scholarship is not being advertised today.";
        // BR2: own program only
        if (st.programId != s.programId) return "This scholarship is only for the " + s.programCode + " program.";
        // BR1: one-scholarship restriction
        if (hasApprovedScholarship(st.studentId)) return "You already have an approved scholarship. A student can get only one.";
        // BR4: apply once per scholarship
        if (hasApplied(st.studentId, s.id)) return "You have already applied for this scholarship.";
        // BR5: merit needs the minimum CGPA, need needs the income limit
        if (!s.isNeed()) {
            if (st.cgpa < s.minCgpa) return String.format("Your CGPA (%.2f) is below the minimum CGPA (%.2f).", st.cgpa, s.minCgpa);
        } else if (income != null && income > s.maxIncome) {
            return String.format("Your family income (%.2f) is above the limit (%.2f).", income, s.maxIncome);
        }
        return null;
    }

    // =====================================================================
    //  4b. APPLICATIONS: Apply, View Status, View Applications, Review, Approve, Reject
    // =====================================================================
    /** Use case: Apply for Scholarship (includes the eligibility check and the one-scholarship restriction). */
    public Result submitApplication(Scholarship s, String incomeText, String docType, File file, boolean confirmed) {
        Result r = new Result();
        User st = currentUser;
        Double income = null;

        if (s.isNeed()) {
            BigDecimal b = incomeText == null || incomeText.trim().isEmpty() ? null : money(incomeText);
            if (b == null || b.signum() < 0) r.error("income", "Enter your family income (0 or more, up to 2 decimals).");
            else income = b.doubleValue();
        }
        if (docType == null) r.error("docType", "Select the document type.");
        else if (s.isNeed() && !docType.equals("Income Proof")) r.error("docType", "A need based scholarship needs an Income Proof.");

        int sizeKb = 0;
        if (file == null) {
            if (s.isNeed()) r.error("file", "Attach your income proof document.");
        } else {
            String n = file.getName();
            String low = n.toLowerCase();
            sizeKb = (int) Math.max(1, (file.length() + 1023) / 1024);
            if (n.length() > 150) r.error("file", "File name can be at most 150 characters.");
            else if (!(low.endsWith(".pdf") || low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".png"))) r.error("file", "File must be PDF, JPG or PNG.");
            else if (file.length() == 0 || sizeKb > 5120) r.error("file", "File size must be between 1 KB and 5 MB.");
        }
        if (!confirmed) r.error("confirm", "Please confirm that the information is correct.");
        if (!r.ok()) return r;

        String problem = checkEligibility(st, s, income);
        if (problem != null) { r.error("_", problem); return r; }

        begin();
        try {
            long id = update("INSERT INTO application(student_id,scholarship_id,family_income,cgpa_at_apply,applied_on,status) VALUES (?,?,?,?,?, 'Pending')",
                    st.studentId, s.id, income, st.cgpa, LocalDateTime.now().format(TS));
            if (file != null)
                update("INSERT INTO supporting_document(application_id,file_name,doc_type,file_size_kb) VALUES (?,?,?,?)", id, file.getName(), docType, sizeKb);
            update("INSERT INTO application_history(application_id,old_status,new_status,changed_by,changed_on,remarks) VALUES (?,NULL,'Pending',?,?, 'Application submitted')",
                    id, st.username, LocalDateTime.now().format(TS));
            commit();
            r.id = id;
            r.message = "Application no. " + id + " submitted. Status: Pending";
        } catch (RuntimeException ex) {
            rollback();
            r.error("_", ex.getMessage());
        }
        return r;
    }

    /** Use case: View Application Status. rows: id, scholarship, applied_on, status, remarks */
    public List<Object[]> myApplications(String status) {
        String sql = "SELECT a.application_id, s.name, a.applied_on, a.status, IFNULL(a.remarks,'') FROM application a " +
                "JOIN scholarship s ON s.scholarship_id = a.scholarship_id WHERE a.student_id = ? ";
        List<Object> p = new ArrayList<>(); p.add(currentUser.studentId);
        if (status != null && !status.equals("All")) { sql += "AND a.status = ? "; p.add(status); }
        return query(sql + "ORDER BY a.application_id DESC", p.toArray());
    }

    /** rows: changed_on, old, new, by, remarks  (BR6) */
    public List<Object[]> applicationHistory(int applicationId) {
        return query("SELECT changed_on, IFNULL(old_status,'-'), new_status, changed_by, IFNULL(remarks,'') FROM application_history WHERE application_id = ? ORDER BY history_id", applicationId);
    }

    /** Use case: View Applications (administration). rows: id, roll_no, name, scholarship, applied_on, cgpa, status */
    public List<Object[]> listApplications(int scholarshipId, String status, String rollNo) {
        String sql = "SELECT a.application_id, st.roll_no, st.full_name, s.name, a.applied_on, a.cgpa_at_apply, a.status FROM application a " +
                "JOIN student st ON st.student_id = a.student_id JOIN scholarship s ON s.scholarship_id = a.scholarship_id WHERE st.roll_no LIKE ? ";
        List<Object> p = new ArrayList<>(); p.add("%" + (rollNo == null ? "" : rollNo.trim()) + "%");
        if (scholarshipId > 0) { sql += "AND a.scholarship_id = ? "; p.add(scholarshipId); }
        if (status != null && !status.equals("All")) { sql += "AND a.status = ? "; p.add(status); }
        return query(sql + "ORDER BY a.application_id DESC", p.toArray());
    }

    /** Detail for the review screen:
     *  0 id, 1 roll, 2 name, 3 program, 4 cgpa_at_apply, 5 scholarship, 6 applied_on, 7 document, 8 status, 9 family_income, 10 student_id, 11 remarks */
    public Object[] applicationDetail(int applicationId) {
        return one("SELECT a.application_id, st.roll_no, st.full_name, p.program_name, a.cgpa_at_apply, s.name, a.applied_on, " +
                "IFNULL((SELECT CONCAT(d.file_name, ' (', d.file_size_kb, ' KB)') FROM supporting_document d WHERE d.application_id = a.application_id),'none'), " +
                "a.status, a.family_income, a.student_id, IFNULL(a.remarks,'') " +
                "FROM application a JOIN student st ON st.student_id = a.student_id JOIN program p ON p.program_id = st.program_id " +
                "JOIN scholarship s ON s.scholarship_id = a.scholarship_id WHERE a.application_id = ?", applicationId);
    }

    /** Use case: Review Applications. */
    public Result markUnderReview(int appId, String remarks) {
        Result r = new Result();
        Object[] d = applicationDetail(appId);
        if (d == null) { r.error("_", "Application not found."); return r; }
        if (!"Pending".equals(d[8])) { r.error("_", "Only a Pending application can be marked Under Review."); return r; }
        String e = maxLen(remarks, 255, "Remarks");
        if (e != null) { r.error("remarks", e); return r; }
        updateStatus(appId, "Under Review", remarks);
        r.message = "Application " + appId + " is now Under Review.";
        return r;
    }

    /** Use case: Approve Applications (enforces the one-scholarship restriction again). */
    public Result approve(int appId, String remarks) {
        Result r = new Result();
        Object[] d = applicationDetail(appId);
        if (d == null) { r.error("_", "Application not found."); return r; }
        String st = (String) d[8];
        if (!(st.equals("Pending") || st.equals("Under Review"))) { r.error("_", "This application is already " + st + "."); return r; }
        String e = maxLen(remarks, 255, "Remarks");
        if (e != null) { r.error("remarks", e); return r; }
        if (hasApprovedScholarship(((Number) d[10]).intValue())) {
            r.error("_", "Cannot approve: this student already has an approved scholarship."); return r;
        }
        updateStatus(appId, "Approved", remarks);
        r.message = "Application " + appId + " approved.";
        return r;
    }

    /** Use case: Reject Applications (remarks are required). */
    public Result reject(int appId, String remarks) {
        Result r = new Result();
        Object[] d = applicationDetail(appId);
        if (d == null) { r.error("_", "Application not found."); return r; }
        String st = (String) d[8];
        if (!(st.equals("Pending") || st.equals("Under Review"))) { r.error("_", "This application is already " + st + "."); return r; }
        String e = required(remarks, "Remarks");
        if (e != null) { r.error("remarks", "Remarks are required when rejecting an application."); return r; }
        e = maxLen(remarks, 255, "Remarks");
        if (e != null) { r.error("remarks", e); return r; }
        updateStatus(appId, "Rejected", remarks);
        r.message = "Application " + appId + " rejected.";
        return r;
    }

    /** Included use case: Update Application Status. Changes the status and writes a history row in one transaction (BR6). */
    private void updateStatus(int appId, String newStatus, String remarks) {
        Object[] old = one("SELECT status FROM application WHERE application_id = ?", appId);
        String rem = remarks == null ? "" : remarks.trim();
        begin();
        try {
            update("UPDATE application SET status = ?, remarks = ? WHERE application_id = ?", newStatus, rem, appId);
            update("INSERT INTO application_history(application_id,old_status,new_status,changed_by,changed_on,remarks) VALUES (?,?,?,?,?,?)",
                    appId, old[0], newStatus, currentUser.username, LocalDateTime.now().format(TS), rem);
            commit();
        } catch (RuntimeException ex) { rollback(); throw ex; }
    }
}
