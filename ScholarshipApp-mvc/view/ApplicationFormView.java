package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import java.awt.*;
import java.io.File;

/** Screen S8: Apply for Scholarship (includes eligibility check and one-scholarship restriction). */
public class ApplicationFormView extends BaseView {
    private final Scholarship s;
    private final JTextField income = field(13), filePath = new JTextField();
    private final JComboBox<String> docType = new JComboBox<>(controller.docTypes());
    private final JCheckBox confirm = new JCheckBox("I confirm that the information I gave is correct.");
    private final JButton submit;
    private File file;

    public ApplicationFormView(Controller controller, Scholarship s) {
        super(controller, "Apply for Scholarship", 600, 620);
        this.s = s;
        User u = controller.getCurrentUser();
        // [P] data the system already knows is filled in and read only
        addField("x1", "Scholarship", false, " ", readOnly(s.name));
        addField("x2", "Full name", false, " ", readOnly(u.fullName));
        addField("x3", "Roll No", false, " ", readOnly(u.rollNo));
        addField("x4", "Program", false, " ", readOnly(u.programName));
        if (!s.isNeed()) addField("x5", "CGPA", false, "Read from your record. Minimum for this scholarship: " + money(s.minCgpa), readOnly(String.format("%.2f", u.cgpa)));
        addField("income", "Family income (per month)", s.isNeed(),
                s.isNeed() ? "0 or more, up to 2 decimals. Maximum for this scholarship: " + money(s.maxIncome) : "Not needed for a merit scholarship.", income);
        income.setEnabled(s.isNeed());
        addField("docType", "Document type", true, " ", docType);
        if (!s.isNeed()) docType.setSelectedItem("Transcript");
        filePath.setEditable(false);
        JPanel fp = new JPanel(new BorderLayout(6, 0)); fp.add(filePath, BorderLayout.CENTER); fp.add(button("Browse...", e -> browse()), BorderLayout.EAST);
        addField("file", "Supporting document", s.isNeed(), "PDF, JPG or PNG. File name max 150 characters. Size 1 KB to 5 MB.", fp);
        addField("confirm", "Declaration", true, " ", confirm);

        submit = button("Submit application", e -> submit());
        JPanel wrap = new JPanel(new BorderLayout()); wrap.add(form, BorderLayout.NORTH);
        content.add(wrap, BorderLayout.CENTER);
        content.add(buttons(submit, button("Cancel", e -> dispose())), BorderLayout.SOUTH);
    }

    private JTextField readOnly(String t) { JTextField f = new JTextField(t); f.setEditable(false); f.setBackground(new Color(0xECEFF1)); return f; }

    private void browse() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PDF, JPG, PNG", "pdf", "jpg", "jpeg", "png"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) { file = fc.getSelectedFile(); filePath.setText(file.getName()); }
    }

    private void submit() {
        Result r = controller.submitApplication(s, income.getText(), (String) docType.getSelectedItem(), file, confirm.isSelected());
        showResult(r);
        if (r.ok()) {
            submit.setEnabled(false);
            JOptionPane.showMessageDialog(this, r.message);
            controller.showMyApplications();   // linkage: go to My Applications
            dispose();
        }
    }
}