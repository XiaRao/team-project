package integration_tests.controller_interactor;

import entity.*;
import frameworksdrivers.persistence.*;
import interfaceadapter.*;
import interfaceadapter.base.*;
import interfaceadapter.createtask.*;
import interfaceadapter.deletetask.*;
import interfaceadapter.edittask.*;
import interfaceadapter.login.*;
import interfaceadapter.logoff.*;
import interfaceadapter.monitoring.*;
import interfaceadapter.session.SessionManager;
import interfaceadapter.signup.*;
import interfaceadapter.welcome.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import usecase.common.TaskFields;
import usecase.createtask.CreateTaskInteractor;
import usecase.deletetask.DeleteTaskInteractor;
import usecase.edittask.EditTaskInteractor;
import usecase.holiday.*;
import usecase.login.LoginInteractor;
import usecase.logoff.LogOffInteractor;
import usecase.monitoring.*;
import usecase.signup.SignUpInteractor;

import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Real controller-to-presenter composition and SQLite; only external APIs are simulated. */
abstract class ControllerFixture {
    static final String READ_WARNING = "WARNING: Local-storage failure. Unable to properly display information.";
    static final String WRITE_WARNING = "WARNING: Local-storage failure. Unable to properly save information.";
    @TempDir Path temp;
    String url;
    SqliteDatabase database;
    SqliteUserRepository users;
    StudentUserFactory factory;
    SessionManager session;
    ViewModelManager navigation;
    LoginViewModel loginModel;
    SignUpViewModel signupModel;
    BaseViewModel baseModel;
    CreateTaskViewModel createModel;
    EditTaskViewModel editModel;
    MonitoringViewModel monitoringModel;
    WelcomeViewModel welcomeModel;
    LoginController login;
    SignUpController signup;
    CreateTaskController create;
    EditTaskController edit;
    DeleteTaskController delete;
    MonitoringController monitoring;
    LogOffController logout;
    LocalDate today;
    Clock clock;
    int stateEvents, navigationEvents;
    final List<String> warnings = new ArrayList<>();
    final List<String> holidayRequests = new ArrayList<>();
    final List<String> prompts = new ArrayList<>();
    HolidayApiBoundary holidayApi = (country, year) -> Set.of();
    AiCommentApiBoundary aiApi = prompt -> "Study advice";

    @BeforeEach void initialize() {
        today = LocalDate.now();
        clock = Clock.fixed(today.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        url = "jdbc:sqlite:" + temp.resolve("planner.db");
        database = new SqliteDatabase(url);
        database.initialize();
        wire();
    }

    void wire() {
        users = new SqliteUserRepository(database);
        factory = new StudentUserFactory(database.readNextUserId());
        session = new SessionManager();
        navigation = new ViewModelManager();
        loginModel = new LoginViewModel(); signupModel = new SignUpViewModel();
        baseModel = new BaseViewModel(); createModel = new CreateTaskViewModel();
        editModel = new EditTaskViewModel(); monitoringModel = new MonitoringViewModel();
        welcomeModel = new WelcomeViewModel();
        stateEvents = 0; navigationEvents = 0; warnings.clear();
        navigation.addListener(new ViewModelManager.Listener() {
            public void stateChanged() { navigationEvents++; }
            public void warningRaised(String message) { warnings.add(message); }
            public void busyChanged(boolean busy) { }
        });
        for (ViewModel<?> model : models()) model.addListener(() -> stateEvents++);
        login = new LoginController(new LoginInteractor(users, session,
                new LoginPresenter(loginModel, baseModel, navigation, Runnable::run)), Runnable::run);
        signup = new SignUpController(new SignUpInteractor(users, factory,
                new SignUpPresenter(signupModel, loginModel, navigation, Runnable::run)), Runnable::run);
        create = new CreateTaskController(new CreateTaskInteractor(users, session,
                new CreateTaskPresenter(createModel, navigation, Runnable::run)), Runnable::run);
        edit = new EditTaskController(new EditTaskInteractor(users, session,
                new EditTaskPresenter(editModel, navigation, Runnable::run)), Runnable::run);
        delete = new DeleteTaskController(new DeleteTaskInteractor(users, session,
                new DeleteTaskPresenter(editModel, navigation, Runnable::run)), Runnable::run);
        monitoring = new MonitoringController(new MonitoringInteractor(users, session,
                new StudentTaskSortingStrategyFactory(), new HolidayLookupService(new SqliteHolidayCache(database),
                (country, year) -> {
                    holidayRequests.add(country.name() + "/" + year);
                    return holidayApi.fetchCountryHolidays(country, year);
                }), prompt -> { prompts.add(prompt); return aiApi.generateComment(prompt); },
                new MonitoringPromptBuilder("{{today}}; select {{selection}}; order {{ordering}}\n{{tasks}}"),
                clock, new MonitoringPresenter(monitoringModel, navigation, Runnable::run)), Runnable::run);
        logout = new LogOffController(new LogOffInteractor(session, new LogOffPresenter(loginModel,
                signupModel, baseModel, createModel, editModel, monitoringModel, welcomeModel,
                navigation, Runnable::run)), Runnable::run);
    }

    List<ViewModel<?>> models() {
        return List.of(loginModel, signupModel, baseModel, createModel, editModel, monitoringModel, welcomeModel);
    }

    List<Object> states() { return models().stream().map(ViewModel::getState).collect(Collectors.toList()); }

    void assertUnchanged(List<Object> before, ViewModelManager.Screen screen, int states, int navigations) {
        for (int index = 0; index < models().size(); index++) assertSame(before.get(index), models().get(index).getState());
        assertEquals(screen, navigation.getActiveView());
        assertEquals(states, stateEvents);
        assertEquals(navigations, navigationEvents);
    }

    void register(String name, String password, Country country) {
        navigation.setActiveView(ViewModelManager.Screen.SIGN_UP);
        signupModel.setState(new SignUpState(name, password, country, null));
        signup.signUp(name, password, country);
    }

    void authenticate(String name, String password) {
        navigation.setActiveView(ViewModelManager.Screen.LOGIN);
        loginModel.setState(new LoginState(name, password, "", null));
        login.login(name, password);
    }

    void authenticated() {
        register("student", "password", Country.CA);
        assertNull(signupModel.getState().error);
        authenticate("student", "password");
        assertEquals(ViewModelManager.Screen.BASE, navigation.getActiveView());
    }

    TaskFields fields(String title, int days, String hours, String progress, DifficultyLevel difficulty) {
        return new TaskFields(title, title + " description", today.plusDays(days).toString(), hours, progress, difficulty);
    }

    void task(String title, int days, String hours, String progress, DifficultyLevel difficulty) {
        TaskFields fields = fields(title, days, hours, progress, difficulty);
        navigation.setActiveView(ViewModelManager.Screen.CREATE_TASK);
        createModel.setState(new CreateTaskState(fields, "", null));
        create.create(fields);
        assertNull(createModel.getState().error);
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    List<String> titles() {
        return monitoringModel.getState().rows.stream().map(row -> row.task.title).collect(Collectors.toList());
    }

    void sql(String sql) {
        database.write(connection -> {
            try (java.sql.Statement statement = connection.createStatement()) { statement.execute(sql); }
            return null;
        });
    }

    void rejectWrite(String event, String table, boolean atCommit) {
        if (atCommit) {
            // Statements succeed; SQLite rejects COMMIT because this foreign key is deferred.
            sql("CREATE TABLE commit_failure (missing_user_id INTEGER REFERENCES users(user_id)"
                    + " DEFERRABLE INITIALLY DEFERRED)");
            sql("CREATE TRIGGER reject_write AFTER " + event + " ON " + table
                    + " BEGIN INSERT INTO commit_failure VALUES(-1); END");
        } else {
            sql("CREATE TRIGGER reject_write BEFORE " + event + " ON " + table
                    + " BEGIN SELECT RAISE(ABORT, 'integration failure'); END");
        }
    }
}
