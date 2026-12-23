package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Screen S9: My Applications / application status with history (student). */
public class ApplicationStatusView extends BaseView {
    private final JComboBox<String> status = new JComboBox<>(new String[]{"All", "Pending", "Under Review", "Approved", "Rejected"});
    private final DefaultTableModel model = model("App no.", "Scholarship", "Applied on", "Status", "Remarks");
    private final JTable table = table(model);
    private final DefaultTableModel hmodel = model("Changed on", "From", "To", "By", "Remarks");

    public ApplicationStatusView(Controller controller) {
        super(controller, "My Applications", 820, 560);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(new JLabel("Status:")); top.add(status);
        status.addActionListener(e -> load());
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) history(); });
        JScrollPane hp = new JScrollPane(table(hmodel)); hp.setBorder(BorderFactory.createTitledBorder("History of the selected application"));
        hp.setPreferredSize(new Dimension(100, 170));
        JPanel center = new JPanel(new BorderLayout(4, 4));
        center.add(top, BorderLayout.NORTH);
        center.add(new JScrollPane(table), BorderLayout.CENTER);
        center.add(hp, BorderLayout.SOUTH);
        content.add(center, BorderLayout.CENTER);
        content.add(buttons(button("Available scholarships", e -> controller.showAvailableScholarships()), button("Close", e -> dispose())), BorderLayout.SOUTH);
        load();
        bind(this::load);
    }

    private void load() {
        fill(model, controller.myApplications((String) status.getSelectedItem()));
        hmodel.setRowCount(0);
        if (model.getRowCount() == 0) showBanner("You have no applications for this filter. You can apply from Available Scholarships.", false);
        else banner.setText(" ");
    }

    private void history() {
        int id = selectedId(table);
        if (id >= 0) fill(hmodel, controller.applicationHistory(id));
    }
}
