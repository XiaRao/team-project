package view;
import interface_adapter.*;
import interface_adapter.welcome.*;
import javax.swing.*;
import java.awt.BorderLayout;
public final class WelcomeView extends JPanel implements ViewModelListener {
    private final WelcomeViewModel model;
    private final JTextArea message = Ui.message();
    public WelcomeView(WelcomeViewModel model, ViewModelManager navigation) {
        super(new BorderLayout()); this.model = model;
        add(Ui.column("Student Task Planner", message,
                Ui.button("welcome.login", "Login", () -> Ui.go(navigation, ViewModelManager.Screen.LOGIN)),
                Ui.button("welcome.signup", "Sign Up", () -> Ui.go(navigation, ViewModelManager.Screen.SIGN_UP))));
        model.addListener(this); stateChanged();
    }
    @Override public void stateChanged() { message.setText(model.getState().message); }
}
