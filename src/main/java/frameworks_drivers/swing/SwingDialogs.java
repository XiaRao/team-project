package frameworks_drivers.swing;
import view.Dialogs;
import javax.swing.JOptionPane;
import java.awt.Component;
public final class SwingDialogs implements Dialogs {
    @Override public boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Please confirm", JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }
    @Override public void warning(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Student Task Planner", JOptionPane.WARNING_MESSAGE);
    }
}
