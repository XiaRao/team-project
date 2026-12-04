package interface_adapter.sign_up;
import interface_adapter.ActionExecutor;
import use_case.sign_up.*;
public final class SignUpController {
    private final SignUpInputBoundary input;
    private final ActionExecutor actions;
    public SignUpController(SignUpInputBoundary input, ActionExecutor actions) { this.input = input; this.actions = actions; }
    public void signUp(String username, String password, entity.Country country) {
        SignUpInputData data = new SignUpInputData(username, password, country);
        actions.execute(() -> input.execute(data));
    }
}
