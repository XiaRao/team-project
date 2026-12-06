package interfaceadapter.login;

import interfaceadapter.ViewModel;

/** Publishes state for the login screen. */
public final class LoginViewModel extends ViewModel<LoginState> {
  /** Creates the view model with an empty login state. */
  public LoginViewModel() {
    super(new LoginState());
  }
}
