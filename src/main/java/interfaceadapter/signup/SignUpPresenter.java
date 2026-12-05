package interfaceadapter.signup;

import interfaceadapter.PresenterSupport;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import interfaceadapter.login.LoginState;
import interfaceadapter.login.LoginViewModel;
import usecase.common.ErrorOutputData;
import usecase.signup.SignUpOutputBoundary;
import usecase.signup.SignUpOutputData;

/** Maps account-registration output into sign-up and login-screen states. */
public final class SignUpPresenter extends PresenterSupport implements SignUpOutputBoundary {
  private final SignUpViewModel signup;
  private final LoginViewModel login;

  /** Creates the account-registration presenter. */
  public SignUpPresenter(SignUpViewModel signup, LoginViewModel login,
                         ViewModelManager navigation, UiDispatcher ui) {
    super(navigation, ui);
    this.signup = signup;
    this.login = login;
  }

  @Override
  public void prepareSuccessView(SignUpOutputData output) {
    ui.dispatch(() -> {
      publish(signup, new SignUpState());
      publish(login, new LoginState("", "", output.confirmation, null));
      navigate(ViewModelManager.Screen.LOGIN);
    });
  }

  @Override
  public void prepareFailView(ErrorOutputData error) {
    ui.dispatch(() -> publish(signup, signup.getState().withError(error)));
  }
}
