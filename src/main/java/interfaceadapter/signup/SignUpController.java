package interfaceadapter.signup;

import interfaceadapter.ActionExecutor;
import usecase.signup.SignUpInputBoundary;
import usecase.signup.SignUpInputData;

/** Converts registration-screen actions into sign-up use-case requests. */
public final class SignUpController {
  private final SignUpInputBoundary input;
  private final ActionExecutor actions;

  /**
   * Creates a controller for user registration.
   *
   * @param input sign-up use-case boundary
   * @param actions executor for use-case work
   */
  public SignUpController(SignUpInputBoundary input, ActionExecutor actions) {
    this.input = input;
    this.actions = actions;
  }

  /**
   * Requests registration with the supplied account details.
   *
   * @param username requested username
   * @param password requested password
   * @param country country used for holiday lookups
   */
  public void signUp(String username, String password, entity.Country country) {
    SignUpInputData data = new SignUpInputData(username, password, country);
    actions.execute(() -> input.execute(data));
  }
}
