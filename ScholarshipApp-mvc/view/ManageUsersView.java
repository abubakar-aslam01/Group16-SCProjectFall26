package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Screen S2: Manage Users. */
public class ManageUsersView extends BaseView {
    private final JTextField search = field(30);
    private final DefaultTableModel model = model("ID", "Username", "Email", "Role", "Roll No", "Active");
    private final JTable table = table(model);
    private final JTextField username = field(30), email = field(100), rollNo = field(20), fullName = field(100), cgpa = field(4);
    private final JPasswordField password = limit(new JPasswordField(), 64);
    private final JComboBox<String> role = new JComboBox<>(new String[]{"Student", "Administration"});
    private final JComboBox<Item> program = new JComboBox<>();
    private final JCheckBox active = new JCheckBox("Account is active", true);
    private Integer editingId = null;

    public ManageUsersView(Controller controller) {
        super(controller, "Manage Users", 860, 700);
        for (Object[] p : controller.listActivePrograms()) program.addItem(new Item(((Number) p[0]).intValue(), (String) p[1]));

        JPanel top = new JPanel(new BorderLayout(6, 6));
        JPanel s = new JPanel(new BorderLayout(6, 0));
        s.add(search, BorderLayout.CENTER);
        s.add(button("Search", e -> load()), BorderLayout.EAST);
        top.add(new JLabel("Search by username or roll no (max 30):"), BorderLayout.NORTH);
        top.add(s, BorderLayout.CENTER);
        JScrollPane sp = new JScrollPane(table); sp.setPreferredSize(new Dimension(100, 150));
        top.add(sp, BorderLayout.SOUTH);

        addField("username", "Username", true, "Max 30. Must be unique.", username);
        addField("email", "Email", true, "Max 100. Format name@domain. Must be unique.", email);
        addField("role", "Role", true, " ", role);
        addField("password", "Password", true, "8 to 64 characters. For an existing user leave empty to keep the old one.", password);
        addField("rollNo", "Roll No", true, "Students only. Max 20. Must be unique.", rollNo);
        addField("fullName", "Full name", true, "Students only. Max 100. Letters and spaces.", fullName);
        addField("program", "Program", true, " ", program);
        addField("cgpa", "CGPA", true, "Students only. 0.00 to 4.00, 2 decimals.", cgpa);
        addField("active", "Status", false, " ", active);

        role.addActionListener(e -> studentFieldsEnabled());
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) loadSelected(); });

        JPanel south = buttons(button("Add new user", e -> newUser()), button("Save", e -> save()),
                dangerButton("Disable / Enable user", e -> toggle()), button("Close", e -> dispose()));
        content.add(top, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(form, BorderLayout.CENTER); bottom.add(south, BorderLayout.SOUTH);
        content.add(bottom, BorderLayout.SOUTH);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        load(); studentFieldsEnabled();
        bind(this::load);      // Observer: reload the table when the data changes
    }

    private void load() { fill(model, controller.listUsers(search.getText())); }

    /** [P] Prevent: student fields are disabled when the role is Administration. */
    private void studentFieldsEnabled() {
        boolean s = "Student".equals(role.getSelectedItem());
        rollNo.setEnabled(s); fullName.setEnabled(s); program.setEnabled(s); cgpa.setEnabled(s);
    }

    private void newUser() {
        editingId = null; table.clearSelection(); clearErrors();
        username.setText(""); email.setText(""); password.setText(""); rollNo.setText(""); fullName.setText(""); cgpa.setText("");
        role.setEnabled(true); role.setSelectedIndex(0); active.setSelected(true); username.requestFocus();
    }

    private void loadSelected() {
        int id = selectedId(table);
        if (id < 0) return;
        Object[] u = controller.getUser(id);
        editingId = id; clearErrors();
        username.setText((String) u[0]); email.setText((String) u[1]); role.setSelectedItem(u[2]); role.setEnabled(false);
        password.setText("");
        rollNo.setText(u[3] == null ? "" : (String) u[3]); fullName.setText(u[4] == null ? "" : (String) u[4]);
        if (u[5] != null) select(program, ((Number) u[5]).intValue());
        cgpa.setText(u[6] == null ? "" : String.format("%.2f", ((Number) u[6]).doubleValue()));
        active.setSelected(((Number) u[7]).intValue() == 1);
        studentFieldsEnabled();
    }

    private void save() {
        Result r = controller.saveUser(editingId, username.getText(), email.getText(), new String(password.getPassword()),
                (String) role.getSelectedItem(), rollNo.getText(), fullName.getText(), itemId(program), cgpa.getText(), active.isSelected());
        showResult(r);
        if (r.ok()) { editingId = (int) r.id; role.setEnabled(false); }
    }

    private void toggle() {
        if (editingId == null) { showBanner("Select a user from the table first.", false); return; }
        boolean enable = !active.isSelected();
        if (!confirm(this, (enable ? "Enable" : "Disable") + " this user?")) return;
        Result r = controller.setUserActive(editingId, enable);
        showResult(r);
        if (r.ok()) active.setSelected(enable);
    }
}
