package view;
import java.awt.Component;
public interface Dialogs {
    boolean confirm(Component parent, String message);
    void warning(Component parent, String message);
}
