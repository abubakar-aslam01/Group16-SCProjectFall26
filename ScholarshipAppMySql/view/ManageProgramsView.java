package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Screen S3: Manage Programs. */
public class ManageProgramsView extends BaseView {
    private final DefaultTableModel model = model("ID", "Code", "Name", "Active");
    private final JTable table = table(model);
    private final JTextField code = field(10), name = field(100);
    private final JCheckBox active = new JCheckBox("Program is active", true);
    private Integer editingId = null;

    public ManageProgramsView(Controller controller) {
        super(controller, "Manage Programs", 620, 520);
        addField("code", "Program code", true, "Max 10 characters. Must be unique.", code);
        addField("name", "Program name", true, "Max 100 characters. Must be unique.", name);
        addField("active", "Status", false, "Programs are disabled, not deleted.", active);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || table.getSelectedRow() < 0) return;
            int r = table.getSelectedRow();
            editingId = selectedId(table); clearErrors();
            code.setText((String) table.getValueAt(r, 1)); name.setText((String) table.getValueAt(r, 2));
            active.setSelected("Yes".equals(table.getValueAt(r, 3)));
        });
        JPanel south = buttons(button("Add new", e -> { editingId = null; table.clearSelection(); code.setText(""); name.setText(""); active.setSelected(true); clearErrors(); }),
                button("Save", e -> save()), button("Close", e -> dispose()));
        JPanel bottom = new JPanel(new BorderLayout()); bottom.add(form, BorderLayout.CENTER); bottom.add(south, BorderLayout.SOUTH);
        content.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        load();
        bind(this::load);
    }

    private void load() { fill(model, controller.listPrograms()); }

    private void save() {
        Result r = controller.saveProgram(editingId, code.getText(), name.getText(), active.isSelected());
        showResult(r);
        if (r.ok()) editingId = (int) r.id;
    }
}
