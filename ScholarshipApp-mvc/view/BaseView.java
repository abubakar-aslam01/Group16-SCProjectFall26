package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.*;
import java.util.*;
import java.util.List;

/** Common look for all screens (Presentation layer): title bar, banner, form rows with * and error text. */
public abstract class BaseView extends JFrame {
    static final Color BLUE = new Color(0x1F4E78), RED = new Color(0xB00020), GREEN = new Color(0x2E7D32), GRAY = new Color(0x666666);

    protected final Controller controller;   // every view talks only to the controller
    protected final JPanel content = new JPanel(new BorderLayout(8, 8));
    protected final JPanel form = new JPanel(new GridBagLayout());
    protected final JLabel banner = new JLabel(" ");
    private int row = 0;
    private final Map<String, JLabel> errLabels = new HashMap<>();
    private final Map<String, String> hints = new HashMap<>();

    protected BaseView(Controller controller, String title, int w, int h) {
        super(title);
        this.controller = controller;
        setSize(w, h);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JLabel bar = new JLabel("  " + title + (controller.getCurrentUser() != null ? "     (" + controller.getCurrentUser().username + " - " + controller.getCurrentUser().role + ")" : ""));
        bar.setOpaque(true); bar.setBackground(BLUE); bar.setForeground(Color.WHITE);
        bar.setFont(bar.getFont().deriveFont(Font.BOLD, 15f));
        bar.setPreferredSize(new Dimension(10, 36));
        banner.setOpaque(true);
        banner.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        content.add(banner, BorderLayout.NORTH);
        add(bar, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
    }

    /** Observer: when the Model's data changes, the controller calls this refresh method. Removed when the window closes. */
    protected void bind(Runnable refresh) {
        controller.addChangeListener(refresh);
        addWindowListener(new WindowAdapter() {
            public void windowClosed(WindowEvent e) { controller.removeChangeListener(refresh); }
        });
    }

    // ---------- form rows ----------
    /** Adds "Label *", the control, and a small line under it (hint, or the error text). */
    protected void addField(String key, String label, boolean required, String hint, JComponent c) {
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(2, 4, 0, 4); g.anchor = GridBagConstraints.NORTHWEST;
        g.gridx = 0; g.gridy = row; g.weightx = 0;
        form.add(new JLabel("<html><nobr><b>" + label + "</b>" + (required ? " <font color='red'>*</font>" : "") + "</nobr></html>"), g);
        g.gridx = 1; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        form.add(c, g);
        JLabel e = new JLabel(hint == null ? " " : hint);
        e.setFont(e.getFont().deriveFont(Font.PLAIN, 11f)); e.setForeground(GRAY);
        g.gridy = row + 1; g.insets = new Insets(0, 4, 4, 4);
        form.add(e, g);
        errLabels.put(key, e);
        hints.put(key, hint == null ? " " : hint);
        row += 2;
    }

    protected void clearErrors() {
        for (Map.Entry<String, JLabel> en : errLabels.entrySet()) {
            en.getValue().setText(hints.get(en.getKey())); en.getValue().setForeground(GRAY);
        }
        banner.setText(" "); banner.setBackground(content.getBackground());
    }

    /** Shows field errors under the fields and general errors / success in the banner. */
    protected void showResult(Result r) {
        clearErrors();
        for (Map.Entry<String, String> en : r.errors.entrySet()) {
            JLabel l = errLabels.get(en.getKey());
            if (l != null) { l.setText("⚠ " + en.getValue()); l.setForeground(RED); }
            else showBanner(en.getValue(), false);
        }
        if (r.ok() && r.message != null) showBanner(r.message, true);
        else if (!r.ok() && r.errors.keySet().stream().allMatch(errLabels::containsKey)) showBanner("Please correct the marked fields.", false);
    }

    protected void showBanner(String text, boolean good) {
        banner.setText(text);
        banner.setForeground(good ? GREEN : RED);
        banner.setBackground(good ? new Color(0xE8F5E9) : new Color(0xFDECEA));
    }

    // ---------- small helpers ----------
    static JButton button(String text, ActionListener a) { JButton b = new JButton(text); b.addActionListener(a); return b; }
    static JButton dangerButton(String text, ActionListener a) { JButton b = button(text, a); b.setForeground(RED); return b; }

    static DefaultTableModel model(String... cols) {
        return new DefaultTableModel(cols, 0) { public boolean isCellEditable(int r, int c) { return false; } };
    }
    static JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setRowHeight(22); t.setAutoCreateRowSorter(true);
        t.getTableHeader().setBackground(new Color(0xDCE8F5));
        return t;
    }
    static void fill(DefaultTableModel m, List<Object[]> rows) { m.setRowCount(0); for (Object[] r : rows) m.addRow(r); }

    /** Value of the first column (the id) of the selected row, or -1. */
    static int selectedId(JTable t) {
        int r = t.getSelectedRow();
        return r < 0 ? -1 : ((Number) t.getValueAt(r, 0)).intValue();
    }

    /** [P] Prevent: the text box does not accept more than max characters. */
    static <T extends JTextComponent> T limit(T c, int max) {
        ((AbstractDocument) c.getDocument()).setDocumentFilter(new DocumentFilter() {
            public void insertString(FilterBypass fb, int o, String s, AttributeSet a) throws BadLocationException {
                if (fb.getDocument().getLength() + s.length() <= max) super.insertString(fb, o, s, a);
            }
            public void replace(FilterBypass fb, int o, int len, String s, AttributeSet a) throws BadLocationException {
                if (s != null && fb.getDocument().getLength() - len + s.length() > max) return;
                super.replace(fb, o, len, s, a);
            }
        });
        return c;
    }
    static JTextField field(int max) { return limit(new JTextField(), max); }
    static JScrollPane area(int rows, int max) {
        JTextArea a = limit(new JTextArea(rows, 20), max); a.setLineWrap(true); a.setWrapStyleWord(true);
        return new JScrollPane(a);
    }
    static JTextArea areaOf(JScrollPane p) { return (JTextArea) p.getViewport().getView(); }

    /** [P] Prevent: a date picker (spinner) shows only valid dates in yyyy-MM-dd. */
    static JSpinner dateSpinner(LocalDate d) {
        JSpinner sp = new JSpinner(new SpinnerDateModel());
        sp.setEditor(new JSpinner.DateEditor(sp, "yyyy-MM-dd"));
        setDate(sp, d);
        return sp;
    }
    static void setDate(JSpinner sp, LocalDate d) { sp.setValue(java.util.Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant())); }
    static String getDate(JSpinner sp) {
        return ((java.util.Date) sp.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString();
    }

    /** Dropdown item holding an id and a text. */
    static class Item {
        final int id; final String text;
        Item(int id, String text) { this.id = id; this.text = text; }
        public String toString() { return text; }
    }
    static Integer itemId(JComboBox<Item> c) { Item i = (Item) c.getSelectedItem(); return i == null ? null : i.id; }
    static void select(JComboBox<Item> c, int id) { for (int i = 0; i < c.getItemCount(); i++) if (c.getItemAt(i).id == id) c.setSelectedIndex(i); }

    static boolean confirm(Component parent, String text) {
        return JOptionPane.showConfirmDialog(parent, text, "Please confirm", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    static JPanel buttons(JComponent... bs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        for (JComponent b : bs) p.add(b);
        return p;
    }
    static String money(Number n) { return n == null ? "-" : String.format("%.2f", n.doubleValue()); }
}