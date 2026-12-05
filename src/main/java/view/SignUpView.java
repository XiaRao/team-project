package view;

import entity.Country;
import interfaceadapter.ViewModelListener;
import interfaceadapter.ViewModelManager;
import interfaceadapter.signup.SignUpController;
import interfaceadapter.signup.SignUpState;
import interfaceadapter.signup.SignUpViewModel;
import java.awt.BorderLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** Displays the registration form and country selection. */
public final class SignUpView extends JPanel implements ViewModelListener {
  private final SignUpViewModel model;
  private final JTextField username = new JTextField(24);
  private final JPasswordField password = new JPasswordField(24);
  private final JComboBox<Country> country = new JComboBox<>(Country.values());
  private final JTextArea message = Ui.message();
  private boolean rendering;

  /** Creates the sign-up screen and connects its actions. */
  public SignUpView(SignUpViewModel model, SignUpController controller,
                    ViewModelManager navigation, Dialogs dialogs) {
    super(new BorderLayout());
    this.model = model;
    username.setName("signup.username");
    password.setName("signup.password");
    country.setName("signup.country");
    Ui.onText(username, this::synchronize);
    Ui.onText(password, this::synchronize);
    country.addActionListener(event -> synchronize());
    add(Ui.column("Sign Up", new JLabel("Username"), username, new JLabel("Password"),
        password, new JLabel("Country"), country, message,
        Ui.row(Ui.button("signup.submit", "Sign Up", () -> {
          SignUpState state = model.getState();
          controller.signUp(state.username, state.password, state.country);
        }),
            Ui.button("signup.cancel", "Cancel", () -> {
              if (dialogs.confirm(this, "Discard registration inputs and return to Welcome?")) {
                model.setState(new SignUpState());
                model.notifyStateChanged();
                Ui.go(navigation, ViewModelManager.Screen.WELCOME);
              }
            }))));
    model.addListener(this);
    stateChanged();
  }

  private void synchronize() {
    if (!rendering) {
      model.setState(model.getState().withDraft(username.getText(),
          new String(password.getPassword()), (Country) country.getSelectedItem()));
    }
  }

  @Override
  public void stateChanged() {
    rendering = true;
    try {
      SignUpState state = model.getState();
      username.setText(state.username);
      password.setText(state.password);
      country.setSelectedItem(state.country);
      message.setText(state.error == null ? "" : state.error.message());
    } finally {
      rendering = false;
    }
  }
}
