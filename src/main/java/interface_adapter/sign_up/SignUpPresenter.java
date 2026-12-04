package interface_adapter.sign_up;
import interface_adapter.*;
import interface_adapter.login.*;
import use_case.common.ErrorOutputData;
import use_case.sign_up.*;
public final class SignUpPresenter extends PresenterSupport implements SignUpOutputBoundary {
    private final SignUpViewModel signup;
    private final LoginViewModel login;
    public SignUpPresenter(SignUpViewModel signup, LoginViewModel login, ViewModelManager navigation, UiDispatcher ui) {
        super(navigation, ui); this.signup = signup; this.login = login;
    }
    @Override public void prepareSuccessView(SignUpOutputData output) {
        ui.dispatch(() -> {
            publish(signup, new SignUpState());
            publish(login, new LoginState("", "", output.confirmation, null));
            navigate(ViewModelManager.Screen.LOGIN);
        });
    }
    @Override public void prepareFailView(ErrorOutputData error) { ui.dispatch(() -> publish(signup, signup.getState().withError(error))); }
}
