package interface_adapter;

import entity.*;
import interface_adapter.base.*;
import interface_adapter.create_task.*;
import interface_adapter.delete_task.*;
import interface_adapter.edit_task.*;
import interface_adapter.log_off.*;
import interface_adapter.login.*;
import interface_adapter.monitoring.*;
import interface_adapter.sign_up.*;
import interface_adapter.welcome.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.*;
import use_case.create_task.CreateTaskOutputData;
import use_case.delete_task.DeleteTaskOutputData;
import use_case.edit_task.*;
import use_case.log_off.LogOffOutputData;
import use_case.login.LoginOutputData;
import use_case.monitoring.*;
import use_case.holiday.HolidayStatus;
import use_case.sign_up.SignUpOutputData;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;

import static interface_adapter.AdapterTestData.*;
import static org.junit.jupiter.api.Assertions.*;

/** Direct output-boundary calls with a queued UI double; no interactor, view, or framework dispatcher. */
class PresenterContractTest {
    final LoginViewModel login = new LoginViewModel();
    final SignUpViewModel signup = new SignUpViewModel();
    final BaseViewModel base = new BaseViewModel();
    final CreateTaskViewModel create = new CreateTaskViewModel();
    final EditTaskViewModel edit = new EditTaskViewModel();
    final MonitoringViewModel monitoring = new MonitoringViewModel();
    final WelcomeViewModel welcome = new WelcomeViewModel();
    final ViewModelManager navigation = new ViewModelManager();
    final List<Runnable> pending = new ArrayList<>();
    final UiDispatcher ui = pending::add;
    final List<String> events = new ArrayList<>(), warnings = new ArrayList<>();
    final ErrorOutputData oldError = new ErrorOutputData("Old error");

    @BeforeEach void seedStatesAndObserve() {
        login.setState(new LoginState("typed", "secret", "Old message", oldError));
        signup.setState(new SignUpState("typed", "secret", Country.US, oldError));
        base.setState(new BaseState(7, "old account", "Old message"));
        create.setState(new CreateTaskState(draft("Unsaved"), "Old message", oldError));
        edit.setState(new EditTaskState(List.of(task(1, "First"), task(2, "Second"), task(3, "Third")),
                2, draft("Unsaved"), "Old message", oldError));
        monitoring.setState(new MonitoringState(List.of(new MonitoringRow(task(1, "Old"),
                "2.0", false, HolidayStatus.HOLIDAY)), SortingStrategy.BY_DIFFICULTY_LEVEL,
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, "Old advice"));
        welcome.setState(new WelcomeState("Old message"));
        navigation.setActiveView(ViewModelManager.Screen.CREATE_TASK);
        models().forEach((name, model) -> model.addListener(() -> events.add(name)));
        navigation.addListener(new ViewModelManager.Listener() {
            public void stateChanged() { events.add("navigate:" + navigation.getActiveView()); }
            public void warningRaised(String message) { warnings.add(message); events.add("warning"); }
            public void busyChanged(boolean busy) { fail("Presenters do not own worker scheduling"); }
        });
    }

    Map<String, ViewModel<?>> models() {
        Map<String, ViewModel<?>> models = new LinkedHashMap<>();
        models.put("login", login); models.put("signup", signup); models.put("base", base);
        models.put("create", create); models.put("edit", edit); models.put("monitoring", monitoring);
        models.put("welcome", welcome);
        return models;
    }
    Map<String, Object> states() {
        Map<String, Object> states = new LinkedHashMap<>();
        models().forEach((name, model) -> states.put(name, model.getState()));
        return states;
    }
    void assertSameStates(Map<String, Object> before) {
        models().forEach((name, model) -> assertSame(before.get(name), model.getState(), name));
    }
    FailureOutputBoundary presenter(String kind) {
        switch (kind) {
            case "login": return new LoginPresenter(login, base, navigation, ui);
            case "signup": return new SignUpPresenter(signup, login, navigation, ui);
            case "create": return new CreateTaskPresenter(create, navigation, ui);
            case "edit": return new EditTaskPresenter(edit, navigation, ui);
            case "delete": return new DeleteTaskPresenter(edit, navigation, ui);
            case "monitoring": return new MonitoringPresenter(monitoring, navigation, ui);
            case "logout": return new LogOffPresenter(login, signup, base, create, edit,
                    monitoring, welcome, navigation, ui);
            default: throw new AssertionError(kind);
        }
    }
    void publishPending() {
        assertEquals(1, pending.size(), "One UI publication per output-boundary call");
        pending.remove(0).run();
        assertTrue(pending.isEmpty());
    }

    static Stream<Arguments> storageFailures() {
        return Stream.of("login", "signup", "create", "edit", "delete", "monitoring", "logout")
                .flatMap(kind -> Stream.of(StorageFailure.Operation.values()).map(operation -> Arguments.of(kind, operation)));
    }
    @ParameterizedTest @MethodSource("storageFailures")
    void storageWarningIsDispatchedWithoutPublishingAnyStateOrNavigation(String kind, StorageFailure.Operation operation) {
        Map<String, Object> before = states();
        presenter(kind).prepareStorageFailure(new StorageFailureOutputData(operation));
        assertSameStates(before); assertTrue(events.isEmpty());
        publishPending();
        assertSameStates(before);
        assertEquals(ViewModelManager.Screen.CREATE_TASK, navigation.getActiveView());
        assertEquals(List.of("warning"), events);
        assertEquals(List.of(operation == StorageFailure.Operation.READ
                ? "WARNING: Local-storage failure. Unable to properly display information."
                : "WARNING: Local-storage failure. Unable to properly save information."), warnings);
    }

    @ParameterizedTest @ValueSource(strings = {"login", "signup", "create", "edit", "delete", "monitoring", "logout"})
    void businessFailureRetainsInputsAndOnlyUpdatesItsTarget(String kind) {
        Map<String, Object> before = states();
        ErrorOutputData failure = new ErrorOutputData(Map.of("title", "Invalid title"));
        presenter(kind).prepareFailView(failure);
        assertSameStates(before); assertTrue(events.isEmpty());
        publishPending();
        String target = kind.equals("delete") ? "edit" : kind;
        if (kind.equals("monitoring") || kind.equals("logout")) {
            assertSameStates(before); assertEquals(List.of("Invalid title"), warnings);
            assertEquals(List.of("warning"), events);
        } else {
            models().forEach((name, model) -> {
                if (name.equals(target)) assertNotSame(before.get(name), model.getState());
                else assertSame(before.get(name), model.getState());
            });
            assertEquals(List.of(target), events); assertTrue(warnings.isEmpty());
            switch (kind) {
                case "login":
                    assertEquals("typed", login.getState().username); assertEquals("secret", login.getState().password);
                    assertEquals("", login.getState().message); assertSame(failure, login.getState().error); break;
                case "signup":
                    assertEquals("typed", signup.getState().username); assertEquals("secret", signup.getState().password);
                    assertEquals(Country.US, signup.getState().country); assertSame(failure, signup.getState().error); break;
                case "create":
                    assertSame(((CreateTaskState) before.get("create")).draft, create.getState().draft);
                    assertEquals("", create.getState().message); assertSame(failure, create.getState().error); break;
                default:
                    EditTaskState previous = (EditTaskState) before.get("edit");
                    assertEquals(previous.tasks, edit.getState().tasks);
                    assertEquals(previous.selectedTaskId, edit.getState().selectedTaskId);
                    assertSame(previous.draft, edit.getState().draft);
                    assertEquals("", edit.getState().message); assertSame(failure, edit.getState().error);
            }
        }
        assertEquals(ViewModelManager.Screen.CREATE_TASK, navigation.getActiveView());
    }

    @Test void loginPublishesClearedCredentialsAndAccountDataBeforeNavigating() {
        Map<String, Object> before = states();
        new LoginPresenter(login, base, navigation, ui).prepareSuccessView(new LoginOutputData(19, "returning", "Logged in"));
        assertSameStates(before); assertTrue(events.isEmpty()); publishPending();
        assertEquals("", login.getState().username); assertEquals("", login.getState().password);
        assertNull(login.getState().error); assertEquals("", login.getState().message);
        assertEquals(19, base.getState().userId); assertEquals("returning", base.getState().username);
        assertEquals("Logged in", base.getState().message);
        assertEquals(List.of("login", "base", "navigate:BASE"), events);
    }

    @Test void signupResetsRegistrationAndStaleLoginStateBeforeNavigating() {
        Map<String, Object> before = states();
        new SignUpPresenter(signup, login, navigation, ui).prepareSuccessView(new SignUpOutputData(19, "new", "Created"));
        assertSameStates(before); assertTrue(events.isEmpty()); publishPending();
        assertEquals("", signup.getState().username); assertEquals("", signup.getState().password);
        assertEquals(Country.CA, signup.getState().country); assertNull(signup.getState().error);
        assertEquals("", login.getState().username); assertEquals("", login.getState().password);
        assertNull(login.getState().error); assertEquals("Created", login.getState().message);
        assertSame(before.get("base"), base.getState(), "Signup must not publish an authenticated account");
        assertEquals(List.of("signup", "login", "navigate:LOGIN"), events);
    }

    @Test void creationSuccessClearsEveryDraftFieldAndPreviousErrorWithoutNavigation() {
        Map<String, Object> before = states();
        new CreateTaskPresenter(create, navigation, ui).prepareSuccessView(new CreateTaskOutputData(task(4, "Saved"), "Created"));
        assertSameStates(before); assertTrue(events.isEmpty()); publishPending();
        assertEmptyDraft(create.getState().draft); assertEquals("Created", create.getState().message);
        assertNull(create.getState().error); assertEquals(List.of("create"), events);
        assertEquals(ViewModelManager.Screen.CREATE_TASK, navigation.getActiveView());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void loadingManagementReplacesStaleListAndClearsTheDraftBeforeNavigation(boolean empty) {
        TaskData completed = TaskData.from(new StudentTaskFactory(9, 7).createStudentTask(
                "Completed", "", LocalDate.of(2030, 1, 1), 1, (byte) 100, DifficultyLevel.EASY));
        List<TaskData> tasks = empty ? List.of() : List.of(completed);
        Map<String, Object> before = states();
        new EditTaskPresenter(edit, navigation, ui).prepareTaskList(new EditTaskListOutputData(tasks));
        assertSameStates(before); assertTrue(events.isEmpty()); publishPending();
        assertEquals(tasks, edit.getState().tasks); assertNull(edit.getState().selectedTaskId);
        assertEmptyDraft(edit.getState().draft); assertNull(edit.getState().error); assertEquals("", edit.getState().message);
        assertEquals(List.of("edit", "navigate:EDIT_TASK"), events);
    }

    @ParameterizedTest @ValueSource(ints = {1, 2, 3})
    void editSuccessReplacesOnlyTheMatchingRowAndPrefillsEveryCommittedField(int taskId) {
        EditTaskState previous = edit.getState();
        TaskData changed = TaskData.from(new StudentTaskFactory(taskId, 7).createStudentTask(
                "Changed", "New description", LocalDate.of(2031, 4, 5), 3.25, (byte) 100, DifficultyLevel.EASY));
        new EditTaskPresenter(edit, navigation, ui).prepareSuccessView(new EditTaskOutputData(changed, "Saved"));
        assertSame(previous, edit.getState()); publishPending();
        assertEquals(3, edit.getState().tasks.size());
        for (int index = 0; index < 3; index++) {
            assertSame(index + 1 == taskId ? changed : previous.tasks.get(index), edit.getState().tasks.get(index));
        }
        assertEquals("First", previous.tasks.get(0).title);
        assertEquals(taskId, edit.getState().selectedTaskId);
        TaskFields fields = edit.getState().draft;
        assertEquals("Changed", fields.title); assertEquals("New description", fields.description);
        assertEquals("2031-04-05", fields.deadline); assertEquals("3.25", fields.estimatedHours);
        assertEquals("100", fields.progress); assertEquals(DifficultyLevel.EASY, fields.difficulty);
        assertNull(edit.getState().error); assertEquals("Saved", edit.getState().message);
        assertEquals(List.of("edit"), events); assertEquals(ViewModelManager.Screen.CREATE_TASK, navigation.getActiveView());
    }

    @ParameterizedTest @ValueSource(ints = {1, 2, 3})
    void deletionSuccessRemovesOnlyItsRowAndClearsSelectionAndDraft(int taskId) {
        EditTaskState previous = edit.getState();
        new DeleteTaskPresenter(edit, navigation, ui).prepareSuccessView(new DeleteTaskOutputData(7, taskId, "Deleted"));
        assertSame(previous, edit.getState()); publishPending();
        List<TaskData> expected = new ArrayList<>(previous.tasks); expected.remove(taskId - 1);
        assertEquals(expected, edit.getState().tasks); assertEquals(3, previous.tasks.size());
        assertNull(edit.getState().selectedTaskId); assertEmptyDraft(edit.getState().draft);
        assertNull(edit.getState().error); assertEquals("Deleted", edit.getState().message);
        assertEquals(List.of("edit"), events); assertEquals(ViewModelManager.Screen.CREATE_TASK, navigation.getActiveView());
    }

    @ParameterizedTest @EnumSource(MonitoringInputData.Intent.class)
    void monitoringPreservesRowsChoicesWorkloadTextAndHolidayStatuses(MonitoringInputData.Intent intent) {
        MonitoringInputData input = new MonitoringInputData(SortingStrategy.BY_DIFFICULTY_LEVEL,
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, intent);
        List<MonitoringTaskData> rows = List.of(
                new MonitoringTaskData(task(1, "Overdue"), MonitoringTaskData.WorkloadKind.OVERDUE, null, HolidayStatus.UNKNOWN),
                new MonitoringTaskData(task(2, "Urgent"), MonitoringTaskData.WorkloadKind.URGENT, null, HolidayStatus.HOLIDAY),
                new MonitoringTaskData(task(3, "Finite"), MonitoringTaskData.WorkloadKind.FINITE, new BigDecimal("2.0"), HolidayStatus.NOT_HOLIDAY));
        Map<String, Object> before = states();
        new MonitoringPresenter(monitoring, navigation, ui).prepareSuccessView(new MonitoringOutputData(rows, input, "Advice", true));
        assertSameStates(before); assertTrue(events.isEmpty()); publishPending();
        MonitoringState state = monitoring.getState();
        assertEquals(3, state.rows.size());
        assertEquals(SortingStrategy.BY_DIFFICULTY_LEVEL, state.selection);
        assertEquals(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, state.ordering); assertEquals("Advice", state.comment);
        String[] hours = {"OVERDUE", "URGENT", "2.0"};
        for (int index = 0; index < 3; index++) {
            assertSame(rows.get(index).task, state.rows.get(index).task);
            assertEquals(rows.get(index).holidayStatus, state.rows.get(index).holidayStatus);
            assertEquals(hours[index], state.rows.get(index).suggestedHours);
            assertEquals(index == 0, state.rows.get(index).overdue);
        }
        assertEquals(List.of("Unable to Retrieve Holiday Data."), warnings);
        assertEquals(intent == MonitoringInputData.Intent.OPEN
                ? List.of("monitoring", "navigate:MONITORING", "warning") : List.of("monitoring", "warning"), events);
        assertEquals(intent == MonitoringInputData.Intent.OPEN
                ? ViewModelManager.Screen.MONITORING : ViewModelManager.Screen.CREATE_TASK, navigation.getActiveView());
    }

    @Test void emptyMonitoringResultReplacesPreviousRowsAndDisplaysTheSuppliedAiErrorWithoutHolidayWarning() {
        MonitoringInputData input = new MonitoringInputData(SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.UPDATE);
        new MonitoringPresenter(monitoring, navigation, ui).prepareSuccessView(new MonitoringOutputData(
                List.of(), input, "Error: Could not retrieve comments from AI.", false));
        publishPending();
        assertTrue(monitoring.getState().rows.isEmpty());
        assertEquals("Error: Could not retrieve comments from AI.", monitoring.getState().comment);
        assertEquals(List.of("monitoring"), events); assertTrue(warnings.isEmpty());
    }

    @Test void logoutClearsEveryAccountStateAndNotifiesEachModelBeforeWelcomeNavigation() {
        Map<String, Object> before = states();
        navigation.addListener(new ViewModelManager.Listener() {
            public void stateChanged() {
                assertEquals("", login.getState().password); assertEquals("", signup.getState().password);
                assertEmptyDraft(create.getState().draft); assertTrue(edit.getState().tasks.isEmpty());
                assertTrue(monitoring.getState().rows.isEmpty()); assertEquals("", monitoring.getState().comment);
            }
            public void warningRaised(String message) { fail(message); }
            public void busyChanged(boolean busy) { fail("Unexpected busy event"); }
        });
        ((LogOffPresenter) presenter("logout")).prepareSuccessView(new LogOffOutputData("Logged off"));
        assertSameStates(before); assertTrue(events.isEmpty()); publishPending();
        models().forEach((name, model) -> assertNotSame(before.get(name), model.getState()));
        assertEquals("", login.getState().username); assertNull(login.getState().error);
        assertEquals("", signup.getState().username); assertEquals(Country.CA, signup.getState().country); assertNull(signup.getState().error);
        assertEquals(0, base.getState().userId); assertEquals("", base.getState().username); assertEquals("", base.getState().message);
        assertNull(create.getState().error); assertEquals("", create.getState().message);
        assertNull(edit.getState().selectedTaskId); assertEmptyDraft(edit.getState().draft); assertNull(edit.getState().error);
        assertEquals(SortingStrategy.BY_DUE_DATE, monitoring.getState().selection);
        assertEquals(SortingStrategy.BY_DUE_DATE, monitoring.getState().ordering);
        assertEquals("Logged off", welcome.getState().message);
        assertEquals(List.of("login", "signup", "base", "create", "edit", "monitoring", "welcome", "navigate:WELCOME"), events);
        assertTrue(warnings.isEmpty());
    }
}
