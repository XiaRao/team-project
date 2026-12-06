package usecase.login;

/** Carries the authenticated account and confirmation to the login presenter. */
public final class LoginOutputData {
  public final int userId;
  public final String username;
  public final String confirmation;

  /** Creates successful authentication output. */
  public LoginOutputData(int userId, String username, String confirmation) {
    this.userId = userId;
    this.username = username;
    this.confirmation = confirmation;
  }
}
