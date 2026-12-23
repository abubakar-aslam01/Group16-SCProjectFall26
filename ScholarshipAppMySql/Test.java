import model.Model;
import model.Model.*;

import java.io.File;
import java.util.List;

/** Console test of the MODEL only (no windows, no controller). It uses its own database, scholarship_test. */
public class Test {
    static int fails = 0;
    static void check(String what, boolean cond) { System.out.println((cond ? "PASS  " : "FAIL  ") + what); if (!cond) fails++; }

    public static void main(String[] a) throws Exception {
        System.setProperty("db.name", "scholarship_test");
        dropTestDatabase();
        Model m = new Model();
        int[] changes = {0};
        m.addChangeListener(() -> changes[0]++);

        check("login wrong password", !m.login("student.one", "bad").ok());
        check("login empty", m.login("", "").errors.size() == 2);
        check("login student", m.login("student.one", "student123").ok());
        User st = m.getCurrentUser();
        List<Scholarship> av = m.listAvailableScholarships(st.programId, "", "All");
        check("2 open scholarships visible", av.size() == 2);
        Scholarship need = av.get(0).isNeed() ? av.get(0) : av.get(1);
        Scholarship merit = av.get(0).isNeed() ? av.get(1) : av.get(0);
        File f = File.createTempFile("income", ".pdf"); java.nio.file.Files.write(f.toPath(), new byte[2000]);
        check("need: income too high", m.submitApplication(need, "99000", "Income Proof", f, true).errors.containsKey("_"));
        check("need: bad income text", m.submitApplication(need, "abc", "Income Proof", f, true).errors.containsKey("income"));
        check("need: no file", m.submitApplication(need, "45000", "Income Proof", null, true).errors.containsKey("file"));
        check("need: not confirmed", m.submitApplication(need, "45000", "Income Proof", f, false).errors.containsKey("confirm"));
        int before = changes[0];
        Result ok = m.submitApplication(need, "45000", "Income Proof", f, true);
        check("need: submit ok -> " + ok.message, ok.ok());
        check("Observer: model told the listeners about the change", changes[0] > before);
        check("duplicate blocked", m.submitApplication(need, "45000", "Income Proof", f, true).errors.containsKey("_"));
        check("merit: cgpa 3.40 < 3.50 blocked", m.submitApplication(merit, null, "Transcript", null, true).errors.containsKey("_"));
        check("my applications has 1", m.myApplications("All").size() == 1);

        m.login("admin", "admin12345");
        int appId = (int) ok.id;
        check("reject needs remarks", m.reject(appId, "").errors.containsKey("remarks"));
        check("mark under review", m.markUnderReview(appId, "checking").ok());
        check("approve", m.approve(appId, "Congrats").ok());
        check("approve again blocked", !m.approve(appId, "").ok());
        check("history has 3 rows (BR6)", m.applicationHistory(appId).size() == 3);
        m.login("student.one", "student123");
        check("BR1: approved student cannot apply to merit", m.submitApplication(merit, null, "Other", null, true).errors.containsKey("_"));

        m.login("admin", "admin12345");
        check("add user ok", m.saveUser(null, "new.user", "new@univ.edu", "password1", "Student", "20-0009", "New User", 1, "3.10", true).ok());
        check("duplicate username", m.saveUser(null, "NEW.user", "x@univ.edu", "password1", "Administration", "", "", null, "", true).errors.containsKey("username"));
        check("bad cgpa", m.saveUser(null, "u2", "u2@univ.edu", "password1", "Student", "20-0010", "U Two", 1, "4.5", true).errors.containsKey("cgpa"));
        check("cannot disable self", !m.setUserActive(m.getCurrentUser().id, false).ok());
        check("program duplicate", m.saveProgram(null, "BS", "Other", true).errors.containsKey("code"));
        Result sc = m.saveScholarship(null, "New Merit", "Merit", 1, "1000", Model.today(), "3.0", null, "CGPA 3+", "");
        check("scholarship saved as Draft", sc.ok());
        check("merit needs min cgpa", m.saveScholarship(null, "X", "Merit", 1, "1000", Model.today(), "", null, "c", "").errors.containsKey("minCgpa"));
        check("past deadline blocked", m.saveScholarship(null, "X", "Need", 1, "1000", "2020-01-01", null, "100", "c", "").errors.containsKey("deadline"));
        check("advertise: end before publish", m.advertise((int) sc.id, Model.today(), "2020-01-01").errors.containsKey("end"));
        check("advertise ok", m.advertise((int) sc.id, Model.today(), Model.today()).ok());
        check("now open", m.getScholarship((int) sc.id).status.equals("Open"));
        check("close", m.closeScholarship((int) sc.id).ok());
        check("db viewer: 8 tables", m.tableNames().size() == 8);
        check("db viewer: sql log not empty", !m.getSqlLog().isEmpty());
        System.out.println(fails == 0 ? "\nALL TESTS PASSED" : "\n" + fails + " TEST(S) FAILED");
        dropTestDatabase();
    }

    static void dropTestDatabase() throws Exception {
        try (java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:mariadb://localhost:3306/", "root", "");
             java.sql.Statement st = c.createStatement()) { st.execute("DROP DATABASE IF EXISTS scholarship_test"); }
    }
}
