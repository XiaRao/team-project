package usecase.login;

/** Carries credentials from the login controller to the login interactor. */
public final class LoginInputData {
  public final String username;
  public final String password;

  /** Creates a login request from supplied credentials. */
  public LoginInputData(String username, String password) {
    this.username = username;
    this.password = password;
  }
}
