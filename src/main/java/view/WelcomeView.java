package view;

import interfaceadapter.ViewModelListener;
import interfaceadapter.ViewModelManager;
import interfaceadapter.welcome.WelcomeViewModel;
import java.awt.BorderLayout;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** Displays the application welcome screen and entry actions. */
public final class WelcomeView extends JPanel implements ViewModelListener {
  private final WelcomeViewModel model;
  private final JTextArea message = Ui.message();

  /** Creates the welcome screen and its navigation actions. */
  public WelcomeView(WelcomeViewModel model, ViewModelManager navigation) {
    super(new BorderLayout());
    this.model = model;
    add(Ui.column("Student Task Planner", message,
        Ui.button("welcome.login", "Login", () -> Ui.go(navigation, ViewModelManager.Screen.LOGIN)),
        Ui.button("welcome.signup", "Sign Up",
            () -> Ui.go(navigation, ViewModelManager.Screen.SIGN_UP))));
    model.addListener(this);
    stateChanged();
  }

  @Override
  public void stateChanged() {
    message.setText(model.getState().message);
  }
}
