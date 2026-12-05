package usecase.login;

/**
 * Persistence input to authentication, never sent to a presenter.
 */
public final class AccountCredentials {
  public final int userId;
  public final String password;

  /** Creates persisted credentials for authentication lookup. */
  public AccountCredentials(int userId, String password) {
    this.userId = userId;
    this.password = password;
  }
}
