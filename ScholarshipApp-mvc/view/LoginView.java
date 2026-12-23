package view;

import controller.Controller;
import model.Model.*;
import javax.swing.*;
import java.awt.*;

/** Screen S1: Login. */
public class LoginView extends BaseView {
    private final JTextField username = field(30);
    private final JPasswordField password = limit(new JPasswordField(), 64);
    private final JCheckBox show = new JCheckBox("Show password");

    public LoginView(Controller controller) {
        super(controller, "Scholarship Management System: Login", 430, 380);
        addField("username", "Username", true, "Letters, digits, dot or underscore. Maximum 30 characters.", username);
        addField("password", "Password", true, "8 to 64 characters. It is hidden while you type.", password);
        show.addActionListener(e -> password.setEchoChar(show.isSelected() ? (char) 0 : '•'));
        JButton login = button("Login", e -> doLogin());
        JPanel south = buttons(login, button("Clear", e -> { username.setText(""); password.setText(""); clearErrors(); }));
        JPanel mid = new JPanel(new BorderLayout());
        mid.add(form, BorderLayout.NORTH);
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT)); p.add(show);
        JPanel stack = new JPanel(new BorderLayout()); stack.add(p, BorderLayout.NORTH); stack.add(south, BorderLayout.CENTER);
        mid.add(stack, BorderLayout.CENTER);
        JLabel demo = new JLabel("<html><small>Demo: admin / admin12345 &nbsp; student.one / student123</small></html>");
        content.add(mid, BorderLayout.CENTER);
        content.add(demo, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(login);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    private void doLogin() {
        Result r = controller.login(username.getText(), new String(password.getPassword()));
        showResult(r);
        if (r.ok()) dispose();   // the controller has already opened the main menu
    }
}
