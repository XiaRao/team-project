package interface_adapter.login;
import interface_adapter.*;
import interface_adapter.base.*;
import use_case.common.ErrorOutputData;
import use_case.login.*;
public final class LoginPresenter extends PresenterSupport implements LoginOutputBoundary {
    private final LoginViewModel login;
    private final BaseViewModel base;
    public LoginPresenter(LoginViewModel login, BaseViewModel base, ViewModelManager navigation, UiDispatcher ui) {
        super(navigation, ui); this.login = login; this.base = base;
    }
    @Override public void prepareSuccessView(LoginOutputData output) {
        ui.dispatch(() -> {
            publish(login, new LoginState());
            publish(base, new BaseState(output.userId, output.username, output.confirmation));
            navigate(ViewModelManager.Screen.BASE);
        });
    }
    @Override public void prepareFailView(ErrorOutputData error) { ui.dispatch(() -> publish(login, login.getState().withError(error))); }
}
