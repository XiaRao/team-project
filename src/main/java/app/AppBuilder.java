package app;

import entity.StudentTaskSortingStrategyFactory;
import entity.StudentUserFactory;
import frameworksdrivers.persistence.SqliteDatabase;
import frameworksdrivers.persistence.SqliteHolidayCache;
import frameworksdrivers.persistence.SqliteUserRepository;
import frameworksdrivers.swing.SerialActionExecutor;
import frameworksdrivers.swing.SwingDialogs;
import frameworksdrivers.swing.SwingUiDispatcher;
import interfaceadapter.ActionExecutor;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import interfaceadapter.base.BaseViewModel;
import interfaceadapter.createtask.CreateTaskController;
import interfaceadapter.createtask.CreateTaskPresenter;
import interfaceadapter.createtask.CreateTaskViewModel;
import interfaceadapter.deletetask.DeleteTaskController;
import interfaceadapter.deletetask.DeleteTaskPresenter;
import interfaceadapter.edittask.EditTaskController;
import interfaceadapter.edittask.EditTaskPresenter;
import interfaceadapter.edittask.EditTaskViewModel;
import interfaceadapter.login.LoginController;
import interfaceadapter.login.LoginPresenter;
import interfaceadapter.login.LoginViewModel;
import interfaceadapter.logoff.LogOffController;
import interfaceadapter.logoff.LogOffPresenter;
import interfaceadapter.monitoring.MonitoringController;
import interfaceadapter.monitoring.MonitoringPresenter;
import interfaceadapter.monitoring.MonitoringViewModel;
import interfaceadapter.session.SessionManager;
import interfaceadapter.signup.SignUpController;
import interfaceadapter.signup.SignUpPresenter;
import interfaceadapter.signup.SignUpViewModel;
import interfaceadapter.welcome.WelcomeViewModel;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.Clock;
import java.util.Objects;
import javax.swing.JFrame;
import javax.swing.WindowConstants;
import usecase.createtask.CreateTaskInteractor;
import usecase.deletetask.DeleteTaskInteractor;
import usecase.edittask.EditTaskInteractor;
import usecase.holiday.HolidayApiBoundary;
import usecase.holiday.HolidayLookupService;
import usecase.login.LoginInteractor;
import usecase.logoff.LogOffInteractor;
import usecase.monitoring.AiCommentApiBoundary;
import usecase.monitoring.MonitoringInteractor;
import usecase.monitoring.MonitoringPromptBuilder;
import usecase.signup.SignUpInteractor;
import view.BaseView;
import view.CreateTaskView;
import view.Dialogs;
import view.EditTaskView;
import view.LoginView;
import view.MonitoringView;
import view.SignUpView;
import view.ViewManager;
import view.WelcomeView;

/**
 * Composition root helper. Construction reads the saved counter before any sign-up is possible.
 */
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

  /** Creates the composition root using the application's SQLite database. */
  public AppBuilder(SqliteDatabase database) {
    this.database = database;
    userFactory = new StudentUserFactory(database.readNextUserId());
  }

  /** Configures the public-holiday API adapter. */
  public AppBuilder withHolidayApi(HolidayApiBoundary api) {
    holidayApi = api;
    return this;
  }

  /** Configures the AI-advice API adapter. */
  public AppBuilder withAiApi(AiCommentApiBoundary api) {
    aiApi = api;
    return this;
  }

  /** Configures the Markdown template used for AI advice. */
  public AppBuilder withPromptTemplate(String template) {
    promptTemplate = template;
    return this;
  }

  /** Configures the clock used by monitoring calculations. */
  public AppBuilder withClock(Clock clock) {
    this.clock = clock;
    return this;
  }

  /** Configures the dispatcher used for UI publications. */
  public AppBuilder withUiDispatcher(UiDispatcher ui) {
    this.ui = ui;
    return this;
  }

  /** Configures the executor used for application actions. */
  public AppBuilder withActions(ActionExecutor actions) {
    this.actions = actions;
    return this;
  }

  /** Configures the dialog implementation used by views. */
  public AppBuilder withDialogs(Dialogs dialogs) {
    this.dialogs = dialogs;
    return this;
  }

  /**
   * Called on the EDT in production; no storage or network operations occur here.
   */
  public Application build() {
    Objects.requireNonNull(holidayApi, "Holiday API");
    Objects.requireNonNull(aiApi, "AI API");
    MonitoringPromptBuilder prompt = new MonitoringPromptBuilder(promptTemplate);
    ViewModelManager navigation = new ViewModelManager();
    SessionManager session = new SessionManager();
    WelcomeViewModel welcome = new WelcomeViewModel();
    LoginViewModel login = new LoginViewModel();
    SignUpViewModel signup = new SignUpViewModel();
    BaseViewModel base = new BaseViewModel();
    CreateTaskViewModel create = new CreateTaskViewModel();
    EditTaskViewModel edit = new EditTaskViewModel();
    MonitoringViewModel monitoring = new MonitoringViewModel();
    SqliteUserRepository users = new SqliteUserRepository(database);
    SerialActionExecutor ownedWorker = actions == null
        ? new SerialActionExecutor(navigation, ui) : null;
    ActionExecutor executor = ownedWorker == null ? actions : ownedWorker;
    // Presenter -> Interactor -> Controller: all runtime dependencies are constructor-injected.
    LoginController loginController = new LoginController(
        new LoginInteractor(
            users,
            session,
            new LoginPresenter(
                login,
                base,
                navigation,
                ui)),
        executor);
    SignUpController signupController = new SignUpController(
        new SignUpInteractor(
            users,
            userFactory,
            new SignUpPresenter(
                signup,
                login,
                navigation,
                ui)),
        executor);
    CreateTaskController createController = new CreateTaskController(
        new CreateTaskInteractor(
            users,
            session,
            new CreateTaskPresenter(
                create,
                navigation,
                ui)),
        executor);
    EditTaskController editController = new EditTaskController(
        new EditTaskInteractor(
            users,
            session,
            new EditTaskPresenter(
                edit,
                navigation,
                ui)),
        executor);
    DeleteTaskController deleteController = new DeleteTaskController(
        new DeleteTaskInteractor(
            users,
            session,
            new DeleteTaskPresenter(
                edit,
                navigation,
                ui)),
        executor);
    MonitoringController monitoringController =
        new MonitoringController(
            new MonitoringInteractor(
                users,
                session,
                new StudentTaskSortingStrategyFactory(),
                new HolidayLookupService(
                    new SqliteHolidayCache(database),
                    holidayApi),
                aiApi,
                prompt,
                clock,
                new MonitoringPresenter(
                    monitoring,
                    navigation,
                    ui)),
            executor);
    LogOffController logoutController = new LogOffController(
        new LogOffInteractor(
            session,
            new LogOffPresenter(
                login,
                signup,
                base,
                create,
                edit,
                monitoring,
                welcome,
                navigation,
                ui)),
        executor);
    ViewManager views = new ViewManager(
        navigation,
        dialogs);
    views.register(ViewModelManager.Screen.WELCOME, new WelcomeView(
        welcome,
        navigation));
    views.register(ViewModelManager.Screen.LOGIN, new LoginView(
        login,
        loginController,
        navigation,
        dialogs));
    views.register(ViewModelManager.Screen.SIGN_UP, new SignUpView(
        signup,
        signupController,
        navigation,
        dialogs));
    views.register(ViewModelManager.Screen.BASE, new BaseView(
        base,
        editController,
        monitoringController,
        logoutController,
        navigation,
        dialogs));
    views.register(ViewModelManager.Screen.CREATE_TASK, new CreateTaskView(
        create,
        createController,
        navigation,
        dialogs));
    views.register(ViewModelManager.Screen.EDIT_TASK, new EditTaskView(
        edit,
        editController,
        deleteController,
        navigation, dialogs));
    views.register(ViewModelManager.Screen.MONITORING, new MonitoringView(
        monitoring,
        monitoringController,
        navigation));
    navigation.notifyStateChanged();
    return new Application(views, navigation, ownedWorker);
  }

  /** Owns the assembled Swing views and any worker created during assembly. */
  public static final class Application implements AutoCloseable {
    public final ViewManager views;
    public final ViewModelManager navigation;
    private final SerialActionExecutor ownedWorker;

    private Application(ViewManager views, ViewModelManager navigation,
                        SerialActionExecutor worker) {
      this.views = views;
      this.navigation = navigation;
      ownedWorker = worker;
    }

    /** Creates and displays the application's main window. */
    public void show() {
      JFrame frame = new JFrame("Student Task Planner");
      frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
      frame.setContentPane(views);
      frame.setSize(1180, 760);
      frame.setLocationRelativeTo(null);
      views.attach(frame);
      frame.addWindowListener(new WindowAdapter() {
        @Override
        public void windowClosing(WindowEvent event) {
          if (!views.isBusy()) {
            close();
            frame.dispose();
          }
        }
      });
      frame.setVisible(true);
    }

    @Override
    public void close() {
      if (ownedWorker != null) {
        ownedWorker.close();
      }
    }
  }
}
