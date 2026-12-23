package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.util.*;

/** Screen S6: Available Scholarships (student). */
public class ScholarshipListView extends BaseView {
    private final JTextField search = field(100);
    private final JComboBox<String> category = new JComboBox<>(new String[]{"All", "Need", "Merit"});
    private final DefaultTableModel model = model("ID", "Name", "Category", "Amount", "Deadline");
    private final JTable table = table(model);

    public ScholarshipListView(Controller controller) {
        super(controller, "Available Scholarships", 760, 460);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        search.setColumns(20);
        top.add(new JLabel("Search by name:")); top.add(search); top.add(new JLabel("Category:")); top.add(category);
        top.add(button("Search", e -> load()));
        table.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) details(); } });
        JPanel center = new JPanel(new BorderLayout(4, 4));
        center.add(top, BorderLayout.NORTH);
        center.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(center, BorderLayout.CENTER);
        content.add(buttons(button("View details", e -> details()), button("Refresh", e -> load()), button("Close", e -> dispose())), BorderLayout.SOUTH);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        load();
        bind(this::load);
    }

    private void load() {
        model.setRowCount(0);
        for (Scholarship s : controller.listAvailableScholarships(search.getText(), (String) category.getSelectedItem()))
            model.addRow(new Object[]{s.id, s.name, s.category, money(s.amount), s.deadline});
        if (model.getRowCount() == 0) showBanner("No open scholarship found for your program.", false); else banner.setText(" ");
    }

    private void details() {
        int id = selectedId(table);
        if (id < 0) { showBanner("Select a scholarship first.", false); return; }
        controller.showScholarshipDetails(id);
    }
}
