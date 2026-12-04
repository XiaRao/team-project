package interface_adapter.login;
import interface_adapter.ActionExecutor;
import use_case.login.*;
public final class LoginController {
    private final LoginInputBoundary input;
    private final ActionExecutor actions;
    public LoginController(LoginInputBoundary input, ActionExecutor actions) { this.input = input; this.actions = actions; }
    public void login(String username, String password) {
        LoginInputData data = new LoginInputData(username, password);
        actions.execute(() -> input.execute(data));
    }
}
