package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;

/** Screen S10: Applications list (administration). Opens the Review screen. */
public class ApplicationListView extends BaseView {
    private final JComboBox<Item> scholarship = new JComboBox<>();
    private final JComboBox<String> status = new JComboBox<>(new String[]{"All", "Pending", "Under Review", "Approved", "Rejected"});
    private final JTextField rollNo = field(20);
    private final DefaultTableModel model = model("App no.", "Roll No", "Name", "Scholarship", "Applied on", "CGPA", "Status");
    private final JTable table = table(model);

    public ApplicationListView(Controller controller) {
        super(controller, "Applications", 940, 480);
        scholarship.addItem(new Item(0, "All"));
        for (Scholarship s : controller.listScholarships()) scholarship.addItem(new Item(s.id, s.name));
        rollNo.setColumns(10);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(new JLabel("Scholarship:")); top.add(scholarship); top.add(new JLabel("Status:")); top.add(status);
        top.add(new JLabel("Roll no:")); top.add(rollNo); top.add(button("Search", e -> load()));
        table.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) review(); } });
        JPanel center = new JPanel(new BorderLayout(4, 4));
        center.add(top, BorderLayout.NORTH); center.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(center, BorderLayout.CENTER);
        content.add(buttons(button("Review selected", e -> review()), button("Refresh", e -> load()), button("Close", e -> dispose())), BorderLayout.SOUTH);
        load();
        bind(this::load);
    }

    private void load() {
        fill(model, controller.listApplications(itemId(scholarship), (String) status.getSelectedItem(), rollNo.getText()));
        if (model.getRowCount() == 0) showBanner("No applications found.", false); else banner.setText(" ");
    }

    private void review() {
        int id = selectedId(table);
        if (id < 0) { showBanner("Select an application first.", false); return; }
        controller.showReview(id);
    }
}
