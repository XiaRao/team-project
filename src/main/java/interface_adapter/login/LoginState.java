package interface_adapter.login;
import use_case.common.ErrorOutputData;
public final class LoginState {
    public final String username, password, message;
    public final ErrorOutputData error;
    public LoginState() { this("", "", "", null); }
    public LoginState(String username, String password, String message, ErrorOutputData error) {
        this.username = username; this.password = password; this.message = message; this.error = error;
    }
    public LoginState withDraft(String username, String password) { return new LoginState(username, password, message, error); }
    public LoginState withError(ErrorOutputData error) { return new LoginState(username, password, "", error); }
}
