package interfaceadapter.logoff;

import interfaceadapter.PresenterSupport;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import interfaceadapter.base.BaseState;
import interfaceadapter.base.BaseViewModel;
import interfaceadapter.createtask.CreateTaskState;
import interfaceadapter.createtask.CreateTaskViewModel;
import interfaceadapter.edittask.EditTaskState;
import interfaceadapter.edittask.EditTaskViewModel;
import interfaceadapter.login.LoginState;
import interfaceadapter.login.LoginViewModel;
import interfaceadapter.monitoring.MonitoringState;
import interfaceadapter.monitoring.MonitoringViewModel;
import interfaceadapter.signup.SignUpState;
import interfaceadapter.signup.SignUpViewModel;
import interfaceadapter.welcome.WelcomeState;
import interfaceadapter.welcome.WelcomeViewModel;
import usecase.logoff.LogOffOutputBoundary;
import usecase.logoff.LogOffOutputData;

/** Clears account-specific view states and returns the user to the welcome screen. */
public final class LogOffPresenter extends PresenterSupport implements LogOffOutputBoundary {
  private final LoginViewModel login;
  private final SignUpViewModel signup;
  private final BaseViewModel base;
  private final CreateTaskViewModel create;
  private final EditTaskViewModel edit;
  private final MonitoringViewModel monitoring;
  private final WelcomeViewModel welcome;

  /** Creates the presenter that resets state after logout. */
  public LogOffPresenter(LoginViewModel login, SignUpViewModel signup, BaseViewModel base,
                         CreateTaskViewModel create, EditTaskViewModel edit,
                         MonitoringViewModel monitoring,
                         WelcomeViewModel welcome, ViewModelManager navigation, UiDispatcher ui) {
    super(navigation, ui);
    this.login = login;
    this.signup = signup;
    this.base = base;
    this.create = create;
    this.edit = edit;
    this.monitoring = monitoring;
    this.welcome = welcome;
  }

  @Override
  public void prepareSuccessView(LogOffOutputData output) {
    ui.dispatch(() -> {
      publish(login, new LoginState());
      publish(signup, new SignUpState());
      publish(base, new BaseState());
      publish(create, new CreateTaskState());
      publish(edit, new EditTaskState());
      publish(monitoring, new MonitoringState());
      publish(welcome, new WelcomeState(output.confirmation));
      navigate(ViewModelManager.Screen.WELCOME);
    });
  }
}
