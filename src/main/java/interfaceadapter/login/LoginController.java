package interfaceadapter.login;

import interfaceadapter.ActionExecutor;
import usecase.login.LoginInputBoundary;
import usecase.login.LoginInputData;

/** Converts login-screen actions into login use-case requests. */
public final class LoginController {
  private final LoginInputBoundary input;
  private final ActionExecutor actions;

  /**
   * Creates a controller for user authentication.
   *
   * @param input login use-case boundary
   * @param actions executor for use-case work
   */
  public LoginController(LoginInputBoundary input, ActionExecutor actions) {
    this.input = input;
    this.actions = actions;
  }

  /**
   * Requests authentication with supplied credentials.
   *
   * @param username username entered by the user
   * @param password password entered by the user
   */
  public void login(String username, String password) {
    LoginInputData data = new LoginInputData(username, password);
    actions.execute(() -> input.execute(data));
  }
}
