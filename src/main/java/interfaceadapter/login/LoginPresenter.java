package interfaceadapter.login;

import interfaceadapter.PresenterSupport;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import interfaceadapter.base.BaseState;
import interfaceadapter.base.BaseViewModel;
import usecase.common.ErrorOutputData;
import usecase.login.LoginOutputBoundary;
import usecase.login.LoginOutputData;

/** Maps authentication output into login and base-screen states. */
public final class LoginPresenter extends PresenterSupport implements LoginOutputBoundary {
  private final LoginViewModel login;
  private final BaseViewModel base;

  /** Creates the authentication presenter. */
  public LoginPresenter(LoginViewModel login, BaseViewModel base,
                        ViewModelManager navigation, UiDispatcher ui) {
    super(navigation, ui);
    this.login = login;
    this.base = base;
  }

  @Override
  public void prepareSuccessView(LoginOutputData output) {
    ui.dispatch(() -> {
      publish(login, new LoginState());
      publish(base, new BaseState(output.userId, output.username, output.confirmation));
      navigate(ViewModelManager.Screen.BASE);
    });
  }

  @Override
  public void prepareFailView(ErrorOutputData error) {
    ui.dispatch(() -> publish(login, login.getState().withError(error)));
  }
}
