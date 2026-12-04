package view;
import interface_adapter.*;
import interface_adapter.login.*;
import javax.swing.*;
import java.awt.BorderLayout;
public final class LoginView extends JPanel implements ViewModelListener {
    private final LoginViewModel model;
    private final JTextField username = new JTextField(24);
    private final JPasswordField password = new JPasswordField(24);
    private final JTextArea message = Ui.message();
    private boolean rendering;
    public LoginView(LoginViewModel model, LoginController controller, ViewModelManager navigation, Dialogs dialogs) {
        super(new BorderLayout()); this.model = model;
        username.setName("login.username"); password.setName("login.password");
        Ui.onText(username, this::synchronize); Ui.onText(password, this::synchronize);
        add(Ui.column("Login", new JLabel("Username"), username, new JLabel("Password"), password, message,
            Ui.row(Ui.button("login.submit", "Login", () -> { LoginState state = model.getState(); controller.login(state.username, state.password); }),
                Ui.button("login.cancel", "Cancel", () -> {
                    if (dialogs.confirm(this, "Discard login inputs and return to Welcome?")) {
                        model.setState(new LoginState()); model.notifyStateChanged(); Ui.go(navigation, ViewModelManager.Screen.WELCOME);
                    }
                }))));
        model.addListener(this); stateChanged();
    }
    private void synchronize() { if (!rendering) model.setState(model.getState().withDraft(username.getText(), new String(password.getPassword()))); }
    @Override public void stateChanged() {
        rendering = true;
        try { LoginState state = model.getState(); username.setText(state.username); password.setText(state.password); message.setText(state.error == null ? state.message : state.error.message()); }
        finally { rendering = false; }
    }
}
