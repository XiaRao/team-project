package use_case.login;
public final class LoginOutputData {
    public final int userId;
    public final String username;
    public final String confirmation;
    public LoginOutputData(int userId, String username, String confirmation) {
        this.userId = userId;
        this.username = username;
        this.confirmation = confirmation;
    }
}
