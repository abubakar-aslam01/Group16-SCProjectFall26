import controller.Controller;
import model.Model;

import javax.swing.*;

/**
 * Start here. MVC wiring:  Model (data + rules)  <->  Controller  <->  Views (screens).
 */
public class Main {
    public static void main(String[] args) {
        Thread.setDefaultUncaughtExceptionHandler((t, e) ->
                JOptionPane.showMessageDialog(null, e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
        Model model = new Model();                     // M: creates the database on the first run
        Controller controller = new Controller(model); // C: knows the model
        SwingUtilities.invokeLater(controller::start); // V: the controller opens the login screen
    }
}
