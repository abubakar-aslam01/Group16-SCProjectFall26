package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;

/** Screen S4: Manage Scholarships. */
public class ManageScholarshipsView extends BaseView {
    private final DefaultTableModel model = model("ID", "Name", "Category", "Program", "Amount", "Deadline", "Status");
    private final JTable table = table(model);
    private final JTextField name = field(100), amount = field(13), minCgpa = field(4), maxIncome = field(13);
    private final JRadioButton need = new JRadioButton("Need based"), merit = new JRadioButton("Merit based");
    private final JComboBox<Item> program = new JComboBox<>();
    private final JSpinner deadline = dateSpinner(LocalDate.now().plusDays(30));
    private final JScrollPane criteria = area(3, 500), description = area(3, 500);
    private final JLabel status = new JLabel("Draft (changes to Open only through Advertise Scholarship)");
    private Integer editingId = null;

    public ManageScholarshipsView(Controller controller) {
        super(controller, "Manage Scholarships", 900, 760);
        for (Object[] p : controller.listActivePrograms()) program.addItem(new Item(((Number) p[0]).intValue(), (String) p[1]));
        ButtonGroup g = new ButtonGroup(); g.add(need); g.add(merit); merit.setSelected(true);
        JPanel cat = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); cat.add(need); cat.add(merit);
        need.addActionListener(e -> categoryChanged()); merit.addActionListener(e -> categoryChanged());

        addField("name", "Scholarship name", true, "Max 100 characters.", name);
        addField("category", "Category", true, " ", cat);
        addField("program", "Offered to program", true, " ", program);
        addField("amount", "Amount", true, "More than 0. Up to 2 decimals.", amount);
        addField("deadline", "Deadline", true, "Pick a date. Today or a later date.", deadline);
        addField("minCgpa", "Minimum CGPA", true, "Merit based only. 0.00 to 4.00.", minCgpa);
        addField("maxIncome", "Maximum family income", true, "Need based only. 0 or more.", maxIncome);
        addField("criteria", "Eligibility criteria", true, "Max 500 characters.", criteria);
        addField("description", "Description", false, "Optional. Max 500 characters.", description);
        addField("status", "Status", false, " ", status);

        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) loadSelected(); });
        JPanel south = buttons(button("New", e -> newOne()), button("Save", e -> save()),
                dangerButton("Close scholarship", e -> closeIt()),
                button("Advertise this scholarship...", e -> advertise()), button("Exit", e -> dispose()));
        JScrollPane sp = new JScrollPane(table); sp.setPreferredSize(new Dimension(100, 150));
        JPanel bottom = new JPanel(new BorderLayout()); bottom.add(form, BorderLayout.CENTER); bottom.add(south, BorderLayout.SOUTH);
        content.add(sp, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        load(); categoryChanged();
        bind(this::load);
    }

    private void load() {
        model.setRowCount(0);
        for (Scholarship s : controller.listScholarships())
            model.addRow(new Object[]{s.id, s.name, s.category, s.programCode, money(s.amount), s.deadline, s.status});
    }

    /** [P] Prevent: the field that does not belong to the category is disabled. */
    private void categoryChanged() {
        minCgpa.setEnabled(merit.isSelected()); maxIncome.setEnabled(need.isSelected());
        if (merit.isSelected()) maxIncome.setText(""); else minCgpa.setText("");
    }

    private void newOne() {
        editingId = null; table.clearSelection(); clearErrors();
        name.setText(""); amount.setText(""); minCgpa.setText(""); maxIncome.setText("");
        areaOf(criteria).setText(""); areaOf(description).setText(""); merit.setSelected(true); categoryChanged();
        setDate(deadline, LocalDate.now().plusDays(30)); status.setText("Draft (changes to Open only through Advertise Scholarship)");
    }

    private void loadSelected() {
        int id = selectedId(table);
        if (id < 0) return;
        Scholarship s = controller.getScholarship(id);
        editingId = id; clearErrors();
        name.setText(s.name); amount.setText(money(s.amount));
        if (s.isNeed()) need.setSelected(true); else merit.setSelected(true);
        categoryChanged();
        select(program, s.programId);
        minCgpa.setText(s.minCgpa == null ? "" : money(s.minCgpa));
        maxIncome.setText(s.maxIncome == null ? "" : money(s.maxIncome));
        areaOf(criteria).setText(s.criteria); areaOf(description).setText(s.description);
        setDate(deadline, LocalDate.parse(s.deadline));
        status.setText(s.status);
    }

    private void save() {
        Result r = controller.saveScholarship(editingId, name.getText(), need.isSelected() ? "Need" : "Merit", itemId(program), amount.getText(),
                getDate(deadline), minCgpa.getText(), maxIncome.getText(), areaOf(criteria).getText(), areaOf(description).getText());
        showResult(r);
        if (r.ok()) { editingId = (int) r.id; status.setText(controller.getScholarship(editingId).status); }
    }

    private void closeIt() {
        if (editingId == null) { showBanner("Select a scholarship from the table first.", false); return; }
        if (!confirm(this, "Close this scholarship? Students will not be able to apply.")) return;
        Result r = controller.closeScholarship(editingId);
        showResult(r);
        if (r.ok()) status.setText("Closed");
    }

    private void advertise() {
        if (editingId == null) { showBanner("Select a scholarship from the table first.", false); return; }
        controller.showAdvertise(editingId);
    }
}
