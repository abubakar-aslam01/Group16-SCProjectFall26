package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Extra screen (admin): shows the database tables, their data and the SQL the program has run. */
public class DatabaseViewerView extends BaseView {
    private final JComboBox<String> tables = new JComboBox<>();
    private final DefaultTableModel model = new DefaultTableModel() { public boolean isCellEditable(int r, int c) { return false; } };
    private final JTable table = table(model);
    private final JTextArea createSql = new JTextArea(6, 20), sqlLog = new JTextArea(8, 20);
    private final JLabel count = new JLabel(" ");

    public DatabaseViewerView(Controller controller) {
        super(controller, "Database Viewer (scholarship.db)", 980, 720);
        for (String t : controller.tableNames()) tables.addItem(t);
        tables.addActionListener(e -> load());
        createSql.setEditable(false); sqlLog.setEditable(false);
        createSql.setLineWrap(true); sqlLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        createSql.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(new JLabel("Table:")); top.add(tables); top.add(button("Refresh", e -> load())); top.add(count);
        JScrollPane c = new JScrollPane(createSql); c.setBorder(BorderFactory.createTitledBorder("How the table was created (CREATE TABLE)"));
        c.setPreferredSize(new Dimension(100, 130));
        JPanel north = new JPanel(new BorderLayout()); north.add(top, BorderLayout.NORTH); north.add(c, BorderLayout.CENTER);

        JScrollPane l = new JScrollPane(sqlLog); l.setBorder(BorderFactory.createTitledBorder("SQL run by the program (newest at the bottom)"));
        l.setPreferredSize(new Dimension(100, 170));
        JPanel center = new JPanel(new BorderLayout(4, 4));
        center.add(north, BorderLayout.NORTH);
        center.add(new JScrollPane(table), BorderLayout.CENTER);
        center.add(l, BorderLayout.SOUTH);
        content.add(center, BorderLayout.CENTER);
        content.add(buttons(button("Close", e -> dispose())), BorderLayout.SOUTH);
        load();
        bind(this::load);
    }

    private void load() {
        String t = (String) tables.getSelectedItem();
        if (t == null) return;
        List<String> cols = controller.columnNames(t);
        List<Object[]> rows = controller.tableRows(t);
        model.setDataVector(rows.toArray(new Object[0][]), cols.toArray());
        count.setText("   " + rows.size() + " row(s), " + cols.size() + " column(s)");
        createSql.setText(controller.createSqlOf(t)); createSql.setCaretPosition(0);
        StringBuilder sb = new StringBuilder();
        for (String s : controller.getSqlLog()) sb.append(s).append('\n');
        sqlLog.setText(sb.toString());
        sqlLog.setCaretPosition(sqlLog.getDocument().getLength());
    }
}