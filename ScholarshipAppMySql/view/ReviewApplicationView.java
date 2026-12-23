package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import java.awt.*;

/** Screen S11: Review, Approve and Reject an application (administration). */
public class ReviewApplicationView extends BaseView {
    private final int appId;
    private final JScrollPane remarks = area(3, 255);
    private final JLabel info = new JLabel(), status = new JLabel();
    private final JButton underReview, approve, reject;

    public ReviewApplicationView(Controller controller, int appId) {
        super(controller, "Review Application no. " + appId, 600, 520);
        this.appId = appId;
        info.setVerticalAlignment(SwingConstants.TOP);
        addField("remarks", "Remarks", false, "Comment for the student (max 255). Required when rejecting.", remarks);
        underReview = button("Mark Under Review", e -> act(controller.markUnderReview(appId, text())));
        approve = button("Approve", e -> { if (confirm(this, "Approve this application? The student gets this scholarship and cannot get any other. This cannot be undone.")) act(controller.approve(appId, text())); });
        reject = dangerButton("Reject", e -> { if (confirm(this, "Reject this application?")) act(controller.reject(appId, text())); });
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(form, BorderLayout.CENTER);
        bottom.add(buttons(underReview, approve, reject, button("Close", e -> dispose())), BorderLayout.SOUTH);
        content.add(new JScrollPane(info), BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        refresh();
        bind(this::refresh);
    }

    private String text() { return areaOf(remarks).getText(); }

    private void act(Result r) {
        showResult(r);
        refresh();
    }

    /** Shows the application and enables only the buttons that make sense for the current status. */
    private void refresh() {
        Object[] d = controller.applicationDetail(appId);
        String st = (String) d[8];
        info.setText("<html><table cellpadding='3'>" +
                "<tr><td><b>Roll No</b></td><td>" + d[1] + "</td></tr><tr><td><b>Name</b></td><td>" + d[2] + "</td></tr>" +
                "<tr><td><b>Program</b></td><td>" + d[3] + "</td></tr><tr><td><b>CGPA at apply</b></td><td>" + money((Number) d[4]) + "</td></tr>" +
                "<tr><td><b>Family income</b></td><td>" + money((Number) d[9]) + "</td></tr>" +
                "<tr><td><b>Scholarship</b></td><td>" + d[5] + "</td></tr><tr><td><b>Applied on</b></td><td>" + d[6] + "</td></tr>" +
                "<tr><td><b>Document</b></td><td>" + d[7] + "</td></tr><tr><td><b>Status</b></td><td><b>" + st + "</b></td></tr></table></html>");
        boolean open = st.equals("Pending") || st.equals("Under Review");
        underReview.setEnabled(st.equals("Pending"));
        approve.setEnabled(open); reject.setEnabled(open);
        areaOf(remarks).setEnabled(open);
    }
}
