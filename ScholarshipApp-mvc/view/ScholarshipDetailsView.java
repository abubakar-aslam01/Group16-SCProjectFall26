package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import java.awt.*;

/** Screen S7: Scholarship Details (student). Opens the Apply screen. */
public class ScholarshipDetailsView extends BaseView {
    public ScholarshipDetailsView(Controller controller, int scholarshipId) {
        super(controller, "Scholarship Details", 560, 460);
        Scholarship s = controller.getScholarship(scholarshipId);
        String html = "<html><table cellpadding='3'>" +
                row("Name", s.name) + row("Category", s.isNeed() ? "Need based" : "Merit based") + row("Offered to program", s.programCode) +
                row("Amount", money(s.amount)) + row("Deadline", s.deadline) +
                (s.isNeed() ? row("Maximum family income", money(s.maxIncome)) : row("Minimum CGPA", money(s.minCgpa))) +
                row("Eligibility", s.criteria) + row("Description", s.description.isEmpty() ? "-" : s.description) + "</table></html>";
        JLabel info = new JLabel(html);
        info.setVerticalAlignment(SwingConstants.TOP);
        JButton apply = button("Apply for this scholarship", e -> { controller.showApplyForm(s); dispose(); });

        // The Apply button is disabled when the student cannot apply (BR1, BR4)
        User st = controller.getCurrentUser();
        String why = null;
        if (controller.hasApplied(s.id)) why = "You have already applied for this scholarship. See My Applications.";
        else if (controller.hasApprovedScholarship()) why = "You already have an approved scholarship, so you cannot apply for another.";
        if (why != null) { apply.setEnabled(false); showBanner(why, false); }

        content.add(new JScrollPane(info), BorderLayout.CENTER);
        content.add(buttons(apply, button("Back to list", e -> dispose())), BorderLayout.SOUTH);
    }

    private static String row(String k, String v) { return "<tr><td valign='top'><b>" + k + "</b></td><td>" + v + "</td></tr>"; }
}
