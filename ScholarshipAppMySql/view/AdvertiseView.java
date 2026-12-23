package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;

/** Screen S5: Advertise Scholarship. */
public class AdvertiseView extends BaseView {
    private final JComboBox<Item> scholarship = new JComboBox<>();
    private final JSpinner publish = dateSpinner(LocalDate.now()), end = dateSpinner(LocalDate.now().plusDays(14));
    private final JLabel summary = new JLabel(" ");

    public AdvertiseView(Controller controller, Integer preselect) {
        super(controller, "Advertise Scholarship", 520, 440);
        addField("scholarship", "Scholarship", true, "Only scholarships in Draft status are listed.", scholarship);
        addField("publish", "Publish date", true, "Pick a date. Today or later.", publish);
        addField("end", "End date", true, "Same as or after the publish date, and not after the deadline.", end);
        scholarship.addActionListener(e -> showSummary());
        loadDrafts(preselect);
        bind(() -> loadDrafts(itemId(scholarship)));
        JPanel south = buttons(button("Publish", e -> publish()), button("Cancel", e -> dispose()));
        JPanel mid = new JPanel(new BorderLayout());
        mid.add(form, BorderLayout.NORTH); mid.add(summary, BorderLayout.CENTER);
        content.add(mid, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
    }

    private void loadDrafts(Integer preselect) {
        scholarship.removeAllItems();
        for (Scholarship s : controller.listDraftScholarships()) scholarship.addItem(new Item(s.id, s.name));
        if (preselect != null) select(scholarship, preselect);
        showSummary();
    }

    private void showSummary() {
        Integer id = itemId(scholarship);
        Scholarship s = id == null ? null : controller.getScholarship(id);
        summary.setText(s == null ? "<html><i>No Draft scholarship available.</i></html>" :
                "<html><b>Scholarship summary (read only)</b><br>Category: " + s.category + "<br>Program: " + s.programCode +
                "<br>Amount: " + money(s.amount) + "<br>Deadline: " + s.deadline + "</html>");
    }

    private void publish() {
        Result r = controller.advertise(itemId(scholarship), getDate(publish), getDate(end));
        showResult(r);
        // the drafts list refreshes itself (Observer)
    }
}
