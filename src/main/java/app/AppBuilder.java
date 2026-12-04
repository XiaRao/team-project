package app;
import entity.*;
import frameworks_drivers.persistence.*;
import frameworks_drivers.swing.*;
import interface_adapter.*;
import interface_adapter.base.*;
import interface_adapter.create_task.*;
import interface_adapter.delete_task.*;
import interface_adapter.edit_task.*;
import interface_adapter.login.*;
import interface_adapter.log_off.*;
import interface_adapter.monitoring.*;
import interface_adapter.session.SessionManager;
import interface_adapter.sign_up.*;
import interface_adapter.welcome.*;
import use_case.create_task.CreateTaskInteractor;
import use_case.delete_task.DeleteTaskInteractor;
import use_case.edit_task.EditTaskInteractor;
import use_case.holiday.*;
import use_case.login.LoginInteractor;
import use_case.log_off.LogOffInteractor;
import use_case.monitoring.*;
import use_case.sign_up.SignUpInteractor;
import view.*;
import javax.swing.*;
import java.awt.event.*;
import java.time.Clock;
import java.util.Objects;
/** Composition root helper. Construction reads the saved counter before any sign-up is possible. */
public final class AppBuilder {
    private final SqliteDatabase database;
    private final StudentUserFactory userFactory;
    private HolidayApiBoundary holidayApi;
    private AiCommentApiBoundary aiApi;
    private String promptTemplate;
    private Clock clock = Clock.systemDefaultZone();
    private UiDispatcher ui = new SwingUiDispatcher();
    private ActionExecutor actions;
    private Dialogs dialogs = new SwingDialogs();
    public AppBuilder(SqliteDatabase database) {
        this.database = database; userFactory = new StudentUserFactory(database.readNextUserId());
    }
    public AppBuilder withHolidayApi(HolidayApiBoundary api) { holidayApi = api; return this; }
    public AppBuilder withAiApi(AiCommentApiBoundary api) { aiApi = api; return this; }
    public AppBuilder withPromptTemplate(String template) { promptTemplate = template; return this; }
    public AppBuilder withClock(Clock clock) { this.clock = clock; return this; }
    public AppBuilder withUiDispatcher(UiDispatcher ui) { this.ui = ui; return this; }
    public AppBuilder withActions(ActionExecutor actions) { this.actions = actions; return this; }
    public AppBuilder withDialogs(Dialogs dialogs) { this.dialogs = dialogs; return this; }
    /** Called on the EDT in production; no storage or network operations occur here. */
    public Application build() {
        Objects.requireNonNull(holidayApi, "Holiday API"); Objects.requireNonNull(aiApi, "AI API");
        MonitoringPromptBuilder prompt = new MonitoringPromptBuilder(promptTemplate);
        ViewModelManager navigation = new ViewModelManager();
        SessionManager session = new SessionManager();
        WelcomeViewModel welcome = new WelcomeViewModel(); LoginViewModel login = new LoginViewModel();
        SignUpViewModel signup = new SignUpViewModel(); BaseViewModel base = new BaseViewModel();
        CreateTaskViewModel create = new CreateTaskViewModel(); EditTaskViewModel edit = new EditTaskViewModel();
        MonitoringViewModel monitoring = new MonitoringViewModel();
        SqliteUserRepository users = new SqliteUserRepository(database);
        SerialActionExecutor ownedWorker = actions == null ? new SerialActionExecutor(navigation, ui) : null;
        ActionExecutor executor = ownedWorker == null ? actions : ownedWorker;
        // Presenter -> Interactor -> Controller: all runtime dependencies are constructor-injected.
        LoginController loginController = new LoginController(new LoginInteractor(users, session,
                new LoginPresenter(login, base, navigation, ui)), executor);
        SignUpController signupController = new SignUpController(new SignUpInteractor(users, userFactory,
                new SignUpPresenter(signup, login, navigation, ui)), executor);
        CreateTaskController createController = new CreateTaskController(new CreateTaskInteractor(users, session,
                new CreateTaskPresenter(create, navigation, ui)), executor);
        EditTaskController editController = new EditTaskController(new EditTaskInteractor(users, session,
                new EditTaskPresenter(edit, navigation, ui)), executor);
        DeleteTaskController deleteController = new DeleteTaskController(new DeleteTaskInteractor(users, session,
                new DeleteTaskPresenter(edit, navigation, ui)), executor);
        MonitoringController monitoringController = new MonitoringController(new MonitoringInteractor(users, session,
                new StudentTaskSortingStrategyFactory(), new HolidayLookupService(new SqliteHolidayCache(database), holidayApi),
                aiApi, prompt, clock, new MonitoringPresenter(monitoring, navigation, ui)), executor);
        LogOffController logoutController = new LogOffController(new LogOffInteractor(session,
                new LogOffPresenter(login, signup, base, create, edit, monitoring, welcome, navigation, ui)), executor);
        ViewManager views = new ViewManager(navigation, dialogs);
        views.register(ViewModelManager.Screen.WELCOME, new WelcomeView(welcome, navigation));
        views.register(ViewModelManager.Screen.LOGIN, new LoginView(login, loginController, navigation, dialogs));
        views.register(ViewModelManager.Screen.SIGN_UP, new SignUpView(signup, signupController, navigation, dialogs));
        views.register(ViewModelManager.Screen.BASE, new BaseView(base, editController, monitoringController, logoutController, navigation, dialogs));
        views.register(ViewModelManager.Screen.CREATE_TASK, new CreateTaskView(create, createController, navigation, dialogs));
        views.register(ViewModelManager.Screen.EDIT_TASK, new EditTaskView(edit, editController, deleteController, navigation, dialogs));
        views.register(ViewModelManager.Screen.MONITORING, new MonitoringView(monitoring, monitoringController, navigation));
        navigation.notifyStateChanged();
        return new Application(views, navigation, ownedWorker);
    }
    public static final class Application implements AutoCloseable {
        public final ViewManager views;
        public final ViewModelManager navigation;
        private final SerialActionExecutor ownedWorker;
        private Application(ViewManager views, ViewModelManager navigation, SerialActionExecutor worker) {
            this.views = views; this.navigation = navigation; ownedWorker = worker;
        }
        public void show() {
            JFrame frame = new JFrame("Student Task Planner"); frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame.setContentPane(views); frame.setSize(1180, 760); frame.setLocationRelativeTo(null); views.attach(frame);
            frame.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent event) { if (!views.isBusy()) { close(); frame.dispose(); } }
            });
            frame.setVisible(true);
        }
        @Override public void close() { if (ownedWorker != null) ownedWorker.close(); }
    }
}
