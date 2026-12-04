package use_case.sign_up;
public final class SignUpOutputData {
    public final int userId;
    public final String username;
    public final String confirmation;
    public SignUpOutputData(int userId, String username, String confirmation) {
        this.userId = userId;
        this.username = username;
        this.confirmation = confirmation;
    }
}
