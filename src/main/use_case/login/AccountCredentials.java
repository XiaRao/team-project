package use_case.login;
/** Persistence input to authentication, never sent to a presenter. */
public final class AccountCredentials {
    public final int userId;
    public final String password;
    public AccountCredentials(int userId, String password) { this.userId = userId; this.password = password; }
}
