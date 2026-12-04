package interface_adapter.log_off;
import interface_adapter.*;
import interface_adapter.login.*;
import interface_adapter.sign_up.*;
import interface_adapter.base.*;
import interface_adapter.create_task.*;
import interface_adapter.edit_task.*;
import interface_adapter.monitoring.*;
import interface_adapter.welcome.*;
import use_case.log_off.*;
public final class LogOffPresenter extends PresenterSupport implements LogOffOutputBoundary {
    private final LoginViewModel login;
    private final SignUpViewModel signup;
    private final BaseViewModel base;
    private final CreateTaskViewModel create;
    private final EditTaskViewModel edit;
    private final MonitoringViewModel monitoring;
    private final WelcomeViewModel welcome;
    public LogOffPresenter(LoginViewModel login, SignUpViewModel signup, BaseViewModel base,
            CreateTaskViewModel create, EditTaskViewModel edit, MonitoringViewModel monitoring,
            WelcomeViewModel welcome, ViewModelManager navigation, UiDispatcher ui) {
        super(navigation, ui); this.login = login; this.signup = signup; this.base = base;
        this.create = create; this.edit = edit; this.monitoring = monitoring; this.welcome = welcome;
    }
    @Override public void prepareSuccessView(LogOffOutputData output) {
        ui.dispatch(() -> {
            publish(login, new LoginState()); publish(signup, new SignUpState()); publish(base, new BaseState());
            publish(create, new CreateTaskState()); publish(edit, new EditTaskState()); publish(monitoring, new MonitoringState());
            publish(welcome, new WelcomeState(output.confirmation)); navigate(ViewModelManager.Screen.WELCOME);
        });
    }
}
