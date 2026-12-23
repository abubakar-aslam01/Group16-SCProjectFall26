package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;

/** The main menu: a menu bar plus big buttons. Different for Student and Administration. */
public class MainMenu extends BaseView {
    private final LinkedHashMap<String, LinkedHashMap<String, Runnable>> menus = new LinkedHashMap<>();

    public MainMenu(Controller controller) {
        super(controller, "Main Menu", 520, 420);
        User u = controller.getCurrentUser();
        if (u.isStudent()) {
            LinkedHashMap<String, Runnable> m = new LinkedHashMap<>();
            m.put("Available Scholarships", () -> controller.showAvailableScholarships());
            m.put("My Applications", () -> controller.showMyApplications());
            menus.put("Scholarships", m);
        } else {
            LinkedHashMap<String, Runnable> m = new LinkedHashMap<>();
            m.put("Manage Users", () -> controller.showManageUsers());
            m.put("Manage Programs", () -> controller.showManagePrograms());
            m.put("Manage Scholarships", () -> controller.showManageScholarships());
            m.put("Advertise Scholarship", () -> controller.showAdvertise(null));
            menus.put("Manage", m);
            LinkedHashMap<String, Runnable> a = new LinkedHashMap<>();
            a.put("View Applications", () -> controller.showApplications());
            menus.put("Applications", a);
            LinkedHashMap<String, Runnable> d = new LinkedHashMap<>();
            d.put("Database Viewer", () -> controller.showDatabaseViewer());
            menus.put("Database", d);
        }
        LinkedHashMap<String, Runnable> acc = new LinkedHashMap<>();
        acc.put("Logout", controller::logout);
        acc.put("Exit", controller::exit);
        menus.put("Account", acc);

        JMenuBar bar = new JMenuBar();
        JPanel grid = new JPanel(new GridLayout(0, 1, 8, 8));
        for (Map.Entry<String, LinkedHashMap<String, Runnable>> m : menus.entrySet()) {
            JMenu jm = new JMenu(m.getKey());
            for (Map.Entry<String, Runnable> item : m.getValue().entrySet()) {
                JMenuItem mi = new JMenuItem(item.getKey());
                mi.addActionListener(e -> item.getValue().run());
                jm.add(mi);
                if (!m.getKey().equals("Account")) {
                    JButton b = button(item.getKey(), e -> item.getValue().run());
                    b.setFont(b.getFont().deriveFont(14f));
                    grid.add(b);
                }
            }
            bar.add(jm);
        }
        grid.add(dangerButton("Logout", e -> controller.logout()));
        setJMenuBar(bar);
        JLabel hello = new JLabel("<html><h2>Welcome, " + (u.isStudent() ? u.fullName : u.username) + "</h2>" +
                (u.isStudent() ? "Roll no " + u.rollNo + " &nbsp;|&nbsp; " + u.programName + " &nbsp;|&nbsp; CGPA " + String.format("%.2f", u.cgpa) : "Administration") + "</html>");
        content.add(hello, BorderLayout.NORTH);
        content.add(grid, BorderLayout.CENTER);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }
}
