package interfaceadapter.login;

import usecase.common.ErrorOutputData;

/** Represents the credential draft and feedback displayed on the login screen. */
public final class LoginState {
  public final String username;
  public final String password;
  public final String message;
  public final ErrorOutputData error;

  /** Creates an empty login-screen state. */
  public LoginState() {
    this("", "", "", null);
  }

  /**
   * Creates a login-screen state.
   *
   * @param username username draft
   * @param password password draft
   * @param message confirmation message
   * @param error login error, if present
   */
  public LoginState(String username, String password, String message, ErrorOutputData error) {
    this.username = username;
    this.password = password;
    this.message = message;
    this.error = error;
  }

  /**
   * Returns this state with replacement credentials.
   *
   * @param username replacement username
   * @param password replacement password
   * @return state containing the replacement credentials
   */
  public LoginState withDraft(String username, String password) {
    return new LoginState(username, password, message, error);
  }

  /**
   * Returns this state with a login error.
   *
   * @param error error to display
   * @return state containing the error
   */
  public LoginState withError(ErrorOutputData error) {
    return new LoginState(username, password, "", error);
  }
}
