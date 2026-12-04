package integration_tests.controller_interactor;

import entity.*;
import interface_adapter.ViewModelManager;
import interface_adapter.create_task.CreateTaskState;
import interface_adapter.edit_task.EditTaskState;
import interface_adapter.login.LoginState;
import interface_adapter.sign_up.SignUpState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.*;
import use_case.session.NotAuthenticated;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AccountTaskIntegrationTest extends ControllerFixture {
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" student ", "x"})
    void signupPreservesCredentialsAndCountryWithoutAuthenticating(String credential) {
        register(credential, credential, Country.US);
        assertNull(signupModel.getState().error);
        assertEquals(ViewModelManager.Screen.LOGIN, navigation.getActiveView());
        assertEquals("", signupModel.getState().username);
        assertEquals("", loginModel.getState().password);
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        StudentTaskUser saved = users.loadUser(1);
        assertEquals(credential, saved.getUsername());
        assertEquals(credential, saved.getPassword());
        assertEquals(Country.US, saved.getCountryCode());
        assertTrue(saved.getTasks().isEmpty());
        assertEquals(1, saved.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(2, database.readNextUserId());
        authenticate(credential, credential);
        assertEquals(1, session.getCurrentUserUniqueId());
        assertEquals(credential, baseModel.getState().username);
    }

    @Test void duplicateSignupIsBusinessFailureAndConsumesNoId() {
        register("student", "first", Country.CA);
        register("student", "second", Country.US);
        assertEquals("Username already exists.", signupModel.getState().error.message());
        assertEquals("student", signupModel.getState().username);
        assertEquals("second", signupModel.getState().password);
        assertEquals(ViewModelManager.Screen.SIGN_UP, navigation.getActiveView());
        assertEquals(2, factory.getNextUniqueId());
        assertEquals(2, database.readNextUserId());
        assertEquals("first", users.loadUser(1).getPassword());
        assertTrue(warnings.isEmpty());
    }

    @Test void signupRequiresCountryWithoutAllocatingOrWriting() {
        register("student", "", null);
        assertTrue(signupModel.getState().error.fieldErrors.containsKey("country"));
        assertEquals(1, database.readNextUserId());
        assertEquals(1, factory.getNextUniqueId());
        assertNull(users.findByUsername("student"));
        assertEquals(ViewModelManager.Screen.SIGN_UP, navigation.getActiveView());
    }

    @ParameterizedTest @CsvSource({"missing, password", "student, wrong"})
    void failedLoginRetainsCredentialsAndExistingSession(String username, String password) {
        authenticated();
        authenticate(username, password);
        assertEquals("Invalid username or password.", loginModel.getState().error.message());
        assertEquals(username, loginModel.getState().username);
        assertEquals(password, loginModel.getState().password);
        assertEquals(1, session.getCurrentUserUniqueId());
        assertEquals(ViewModelManager.Screen.LOGIN, navigation.getActiveView());
        assertTrue(warnings.isEmpty());
    }

    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\t"})
    void creationDefaultsPersistAndResetTheDraft(String omitted) {
        authenticated();
        task("Defaults", 0, omitted, omitted, null);
        StudentTask saved = users.loadUser(1).getTask(1);
        assertEquals(10, saved.getEstimatedHoursToCompleteTask());
        assertEquals(0, saved.getCompletionProgress());
        assertEquals(DifficultyLevel.AVERAGE, saved.getDifficultyLevel());
        assertEquals(today, saved.getDeadline());
        assertEquals("", createModel.getState().draft.title);
        assertEquals("Task created successfully.", createModel.getState().message);
        assertEquals(2, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
    }

    @ParameterizedTest @CsvSource({"0, EASY", "1, AVERAGE", "99, DIFFICULT", "100, EASY"})
    void allSuppliedFieldsSurviveCreationAndEditing(int progress, DifficultyLevel difficulty) {
        authenticated();
        task("Initial", -1, "2.75", Integer.toString(progress), difficulty);
        edit.load();
        TaskData row = editModel.getState().tasks.get(0);
        assertEquals("Initial", row.title);
        assertEquals("Initial description", row.description);
        assertEquals(today.minusDays(1), row.deadline);
        assertEquals(2.75, row.estimatedHours);
        assertEquals(progress, row.progress);
        assertEquals(difficulty, row.difficulty);
        editModel.setState(editModel.getState().select(1));
        TaskFields changed = fields("Edited", 7, "5.5", Integer.toString(progress), difficulty);
        edit.save(1, changed);
        StudentTask saved = users.loadUser(1).getTask(1);
        assertEquals("Edited", saved.getTitle());
        assertEquals("Edited description", saved.getDescription());
        assertEquals(today.plusDays(7), saved.getDeadline());
        assertEquals(5.5, saved.getEstimatedHoursToCompleteTask());
        assertEquals(progress, saved.getCompletionProgress());
        assertEquals(difficulty, saved.getDifficultyLevel());
        assertEquals(1, saved.getUniqueTaskId());
        assertEquals(1, saved.getUniqueUserId());
        assertEquals(2, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
        assertEquals("Task saved successfully.", editModel.getState().message);
        assertEquals("Edited", editModel.getState().tasks.get(0).title);
        assertEquals(ViewModelManager.Screen.EDIT_TASK, navigation.getActiveView());
    }

    static Stream<Arguments> invalidTaskInputs() {
        String date = "2027-01-01";
        List<Arguments> cases = new ArrayList<>();
        cases.add(Arguments.of(null, "general"));
        for (String title : Arrays.asList(null, "")) cases.add(Arguments.of(new TaskFields(title, "", date, "1", "0", DifficultyLevel.EASY), "title"));
        cases.add(Arguments.of(new TaskFields("Task", null, date, "1", "0", DifficultyLevel.EASY), "description"));
        for (String deadline : Arrays.asList(null, "", "invalid", "2026-02-30")) cases.add(Arguments.of(new TaskFields("Task", "", deadline, "1", "0", DifficultyLevel.EASY), "deadline"));
        for (String hours : List.of("0", "-1", "NaN", "Infinity", "-Infinity", "abc")) cases.add(Arguments.of(new TaskFields("Task", "", date, hours, "0", DifficultyLevel.EASY), "hours"));
        for (String progress : List.of("-1", "101", "256", "0.5", "abc", "9999999999999999999")) cases.add(Arguments.of(new TaskFields("Task", "", date, "1", progress, DifficultyLevel.EASY), "progress"));
        return cases.stream();
    }

    @ParameterizedTest @MethodSource("invalidTaskInputs")
    void invalidCreationRetainsDraftAndDoesNotPersistOrAllocate(TaskFields fields, String error) {
        authenticated();
        createModel.setState(new CreateTaskState(fields, "", null));
        navigation.setActiveView(ViewModelManager.Screen.CREATE_TASK);
        create.create(fields);
        assertTrue(createModel.getState().error.fieldErrors.containsKey(error));
        assertSame(fields, createModel.getState().draft);
        assertTrue(users.loadUser(1).getTasks().isEmpty());
        assertEquals(1, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
        assertEquals(ViewModelManager.Screen.CREATE_TASK, navigation.getActiveView());
        assertTrue(warnings.isEmpty());
    }

    @ParameterizedTest @MethodSource("invalidTaskInputs")
    void invalidEditRetainsDraftAndSavedFields(TaskFields fields, String error) {
        authenticated(); task("Original", 2, "10", "30", DifficultyLevel.AVERAGE);
        edit.load();
        editModel.setState(editModel.getState().select(1).withDraft(fields));
        edit.save(1, fields);
        assertTrue(editModel.getState().error.fieldErrors.containsKey(error));
        assertSame(fields, editModel.getState().draft);
        assertEquals("Original", editModel.getState().tasks.get(0).title);
        assertEquals("Original", users.loadUser(1).getTask(1).getTitle());
        assertEquals(30, users.loadUser(1).getTask(1).getCompletionProgress());
        assertEquals(2, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
        assertEquals(ViewModelManager.Screen.EDIT_TASK, navigation.getActiveView());
        assertTrue(warnings.isEmpty());
    }

    @ParameterizedTest @ValueSource(strings = {"hours", "progress", "difficulty"})
    void editingDoesNotReapplyCreationDefaults(String field) {
        authenticated(); task("Original", 2, "10", "30", DifficultyLevel.AVERAGE); edit.load();
        TaskFields fields = fields("Edited", 2, field.equals("hours") ? "" : "1",
                field.equals("progress") ? "" : "0", field.equals("difficulty") ? null : DifficultyLevel.EASY);
        editModel.setState(editModel.getState().select(1).withDraft(fields));
        edit.save(1, fields);
        assertTrue(editModel.getState().error.fieldErrors.containsKey(field));
        assertEquals("Original", users.loadUser(1).getTask(1).getTitle());
    }

    @Test void managementIncludesCompletedTasksAndAcceptsAnEmptyAccount() {
        authenticated(); edit.load();
        assertTrue(editModel.getState().tasks.isEmpty());
        task("Completed", 0, "1", "100", DifficultyLevel.EASY);
        edit.load();
        assertEquals(100, editModel.getState().tasks.get(0).progress);
        editModel.setState(editModel.getState().select(1));
        edit.save(1, fields("Reopened", 2, "1", "50", DifficultyLevel.EASY));
        monitoring.open();
        assertEquals(List.of("Reopened"), titles());
        edit.load(); editModel.setState(editModel.getState().select(1));
        edit.save(1, fields("Reopened", 2, "1", "100", DifficultyLevel.EASY));
        monitoring.open();
        assertTrue(titles().isEmpty());
        assertEquals(2, prompts.size());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void missingTaskDoesNotChangeAnotherAccountsTask(boolean deletion) {
        authenticated(); task("Private", 3, "1", "0", DifficultyLevel.EASY);
        logout.logOff(); register("other", "", Country.US); authenticate("other", ""); edit.load();
        if (deletion) delete.delete(1);
        else edit.save(1, fields("Hacked", 2, "1", "0", DifficultyLevel.EASY));
        assertEquals("Task not found.", editModel.getState().error.message());
        assertEquals("Private", users.loadUser(1).getTask(1).getTitle());
        assertTrue(users.loadUser(2).getTasks().isEmpty());
        assertTrue(warnings.isEmpty());
    }

    @Test void persistentControllersScopeOverlappingTaskIdsToTheCurrentAccount() {
        authenticated(); task("First", 2, "1", "0", DifficultyLevel.EASY);
        logout.logOff(); register("other", "", Country.US); authenticate("other", "");
        task("Second", 2, "1", "0", DifficultyLevel.EASY); edit.load();
        assertEquals(2, editModel.getState().tasks.get(0).userId);
        editModel.setState(editModel.getState().select(1));
        edit.save(1, fields("Second edited", 2, "1", "10", DifficultyLevel.AVERAGE));
        monitoring.open(); assertEquals(List.of("Second edited"), titles());
        assertEquals("First", users.loadUser(1).getTask(1).getTitle());
        edit.load(); delete.delete(1);
        assertTrue(editModel.getState().tasks.isEmpty());
        assertNull(editModel.getState().selectedTaskId);
        assertEquals("", editModel.getState().draft.title);
        assertTrue(users.loadUser(2).getTasks().isEmpty());
        assertEquals(2, users.loadUser(2).studentTaskFactory.getNextTaskUniqueId());
        task("Next second", 3, "1", "0", DifficultyLevel.EASY);
        assertEquals("Next second", users.loadUser(2).getTask(2).getTitle());
        assertEquals("First", users.loadUser(1).getTask(1).getTitle());
    }

    @Test void restartRestoresAccountsCountryAndCountersWithoutReallocating() {
        authenticated(); task("Deleted", 2, "1", "0", DifficultyLevel.EASY);
        edit.load(); delete.delete(1);
        wire();
        authenticate("student", "password");
        assertEquals(1, session.getCurrentUserUniqueId());
        task("After restart", 4, "2.5", "40", DifficultyLevel.DIFFICULT);
        assertEquals("After restart", users.loadUser(1).getTask(2).getTitle());
        logout.logOff(); register("new", "", Country.US);
        assertEquals(Country.US, users.loadUser(2).getCountryCode());
        assertEquals(3, database.readNextUserId());
    }

    @Test void logoutClearsAllAccountModelsBeforeWelcomeAndPreservesStoredData() {
        authenticated(); task("Saved", 2, "1", "0", DifficultyLevel.EASY); edit.load(); monitoring.open();
        loginModel.setState(new LoginState("old", "secret", "", null));
        signupModel.setState(new SignUpState("old", "secret", Country.US, null));
        createModel.setState(new CreateTaskState(fields("Unsaved", 3, "2", "30", DifficultyLevel.EASY), "", null));
        editModel.setState(editModel.getState().select(1));
        monitoring.update(SortingStrategy.BY_DIFFICULTY_LEVEL, SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);
        AtomicBoolean welcomeObserved = new AtomicBoolean();
        navigation.addListener(new ViewModelManager.Listener() {
            @Override public void stateChanged() {
                if (navigation.getActiveView() == ViewModelManager.Screen.WELCOME) {
                    assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
                    assertClearedAccountModels();
                    assertEquals("You are now logged off.", welcomeModel.getState().message);
                    welcomeObserved.set(true);
                }
            }
            @Override public void warningRaised(String message) { fail(message); }
            @Override public void busyChanged(boolean busy) { }
        });

        logout.logOff();

        assertTrue(welcomeObserved.get(), "Welcome observers must see the cleared session and models");
        assertEquals(ViewModelManager.Screen.WELCOME, navigation.getActiveView());
        assertEquals("Saved", users.loadUser(1).getTask(1).getTitle());
        assertFalse(new frameworks_drivers.persistence.SqliteHolidayCache(database)
                .findCountryYears(Country.CA, Set.of(today.plusDays(2).getYear())).isEmpty());
    }

    void assertClearedAccountModels() {
        assertEquals("", loginModel.getState().username);
        assertEquals("", loginModel.getState().password);
        assertEquals("", signupModel.getState().username);
        assertEquals("", signupModel.getState().password);
        assertEquals(Country.CA, signupModel.getState().country);
        assertEquals(0, baseModel.getState().userId);
        assertEquals("", baseModel.getState().username);
        assertEquals("", createModel.getState().draft.title);
        assertTrue(editModel.getState().tasks.isEmpty());
        assertNull(editModel.getState().selectedTaskId);
        assertEquals("", editModel.getState().draft.title);
        assertTrue(monitoringModel.getState().rows.isEmpty());
        assertEquals("", monitoringModel.getState().comment);
        assertEquals(SortingStrategy.BY_DUE_DATE, monitoringModel.getState().selection);
        assertEquals(SortingStrategy.BY_DUE_DATE, monitoringModel.getState().ordering);
    }

    @ParameterizedTest @ValueSource(strings = {"CREATE", "LOAD", "SAVE", "DELETE", "OPEN", "UPDATE"})
    void authenticatedControllersRejectExecutionsAfterLogout(String action) {
        authenticated(); task("Private", 2, "1", "0", DifficultyLevel.EASY); logout.logOff();
        TaskFields valid = fields("Attempted change", 3, "2", "50", DifficultyLevel.EASY);
        switch (action) {
            case "CREATE":
                create.create(valid);
                assertEquals("Please log in first.", createModel.getState().error.message()); break;
            case "LOAD":
                edit.load();
                assertEquals("Please log in first.", editModel.getState().error.message()); break;
            case "SAVE":
                edit.save(1, valid);
                assertEquals("Please log in first.", editModel.getState().error.message()); break;
            case "DELETE":
                delete.delete(1);
                assertEquals("Please log in first.", editModel.getState().error.message()); break;
            case "OPEN": monitoring.open(); break;
            default: monitoring.update(SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        }
        if (action.equals("OPEN") || action.equals("UPDATE")) assertEquals(List.of("Please log in first."), warnings);
        else assertTrue(warnings.isEmpty());
        assertEquals(ViewModelManager.Screen.WELCOME, navigation.getActiveView());
        assertEquals("Private", users.loadUser(1).getTask(1).getTitle());
        assertEquals(2, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
        assertTrue(prompts.isEmpty());
        assertTrue(holidayRequests.isEmpty());
    }
}
