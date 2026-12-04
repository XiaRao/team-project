package use_case;
import entity.*;
import interface_adapter.session.SessionManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import support.*;
import use_case.common.*;
import use_case.login.*;
import use_case.sign_up.*;
import use_case.create_task.*;
import use_case.edit_task.*;
import use_case.delete_task.*;
import use_case.log_off.*;
import use_case.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;
class MutationInteractorsTest {
    FakeUsers users; SessionManager session; OutputRecorder output; StudentTaskUser owner;
    @BeforeEach void setup() {
        users = new FakeUsers(); session = new SessionManager(); output = new OutputRecorder();
        owner = new StudentUserFactory().createStudentUser("student", "password", Country.CA);
        users.accounts.put(owner.getUniqueUserId(), owner); session.setCurrentUserUniqueId(owner.getUniqueUserId());
    }
    TaskFields fields(String title, String hours, String progress) { return new TaskFields(title, "", LocalDate.now().plusDays(4).toString(), hours, progress, DifficultyLevel.AVERAGE); }
    StudentTask task(int progress) {
        StudentTask task = owner.studentTaskFactory.createStudentTask("Original", "description", LocalDate.now(), 10, (byte) progress, DifficultyLevel.DIFFICULT);
        owner.addTask(task); return task;
    }
    @Test void loginPublishesOnlyAfterRestorationAndUpdatesTheSharedSession() {
        session.clearUser(); new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertEquals(1, session.getCurrentUserUniqueId()); assertEquals(1, output.login.userId); assertEquals(0, users.writes);
    }
    @Test void badCredentialsPreserveSession() {
        session.setCurrentUserUniqueId(99); new LoginInteractor(users, session, output).execute(new LoginInputData("student", "wrong"));
        assertEquals(99, session.getCurrentUserUniqueId()); assertEquals("Invalid username or password.", output.error.message()); assertEquals(0, output.successes);
    }
    @Test void restorationFailureDoesNotPartiallyLogIn() {
        session.clearUser(); users.failLoad = true;
        new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId); assertEquals(StorageFailure.Operation.READ, output.storage.operation);
    }
    @Test void loginReadFailurePreservesPreviousSession() {
        session.setCurrentUserUniqueId(99); users.failRead = true;
        new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertEquals(99, session.getCurrentUserUniqueId()); assertNotNull(output.storage);
    }
    @Test void signupAcceptsBlankCredentialsWithoutLoggingIn() {
        session.clearUser(); StudentUserFactory factory = new StudentUserFactory(2);
        users.beforeWrite = () -> assertEquals(2, factory.getNextUniqueId());
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("", "", Country.US));
        assertEquals(2, output.signup.userId); assertEquals(3, factory.getNextUniqueId()); assertEquals(3, users.savedCounter);
        assertEquals(1, users.writtenUser.studentTaskFactory.getNextTaskUniqueId()); assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
    }
    @Test void signupRejectsDuplicateBeforeAllocating() {
        StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("student", "other", Country.CA));
        assertEquals("Username already exists.", output.error.message()); assertEquals(2, factory.getNextUniqueId()); assertEquals(0, users.writes);
    }
    @Test void signupMissingCountryDoesNotReadOrAllocate() {
        StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", null));
        assertTrue(output.error.fieldErrors.containsKey("country")); assertEquals(0, users.reads); assertEquals(2, factory.getNextUniqueId());
    }
    @Test void signupWriteFailureClosesMementoBeforeWarningAndAllowsRetry() {
        StudentUserFactory factory = new StudentUserFactory(2); users.failWrite = true;
        output.onFailure = () -> { assertEquals(2, factory.getNextUniqueId()); try (UserFactory.CounterMemento ignored = factory.beginCounterChange()) { } };
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertFalse(users.accounts.containsKey(2));
        users.failWrite = false; interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(2, output.signup.userId);
    }
    @Test void signupReadFailureAndExhaustionDoNotWrite() {
        users.failRead = true; StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(2, factory.getNextUniqueId()); assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        users.failRead = false; output = new OutputRecorder(); factory = new StudentUserFactory(Integer.MAX_VALUE);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", Country.CA));
        assertNotNull(output.error); assertEquals(0, users.writes);
    }
    @Test void creationDefaultsAndPublicationAreTransactional() {
        users.beforeWrite = () -> { assertTrue(owner.getTasks().isEmpty()); assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId()); };
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(new TaskFields("Task", "", LocalDate.now().toString(), "", "", null)));
        assertEquals(10, output.create.task.estimatedHours); assertEquals(0, output.create.task.progress); assertEquals(DifficultyLevel.AVERAGE, output.create.task.difficulty);
        assertEquals(2, users.savedCounter); assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId()); assertSame(users.writtenTask, owner.getTask(1));
    }
    @Test void creationPermitsCompletedAndPastTasks() {
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(new TaskFields(" ", "", LocalDate.now().minusDays(1).toString(), "1", "100", DifficultyLevel.EASY)));
        assertEquals(100, output.create.task.progress); assertEquals(" ", output.create.task.title);
    }
    static Stream<Arguments> invalidFields() {
        String date = LocalDate.now().toString();
        return Stream.of(
            Arguments.of(new TaskFields("", "", date, "1", "0", DifficultyLevel.EASY), "title"),
            Arguments.of(new TaskFields(null, "", date, "1", "0", DifficultyLevel.EASY), "title"),
            Arguments.of(new TaskFields("Task", null, date, "1", "0", DifficultyLevel.EASY), "description"),
            Arguments.of(new TaskFields("Task", "", "2026-02-30", "1", "0", DifficultyLevel.EASY), "deadline"),
            Arguments.of(new TaskFields("Task", "", null, "1", "0", DifficultyLevel.EASY), "deadline"),
            Arguments.of(new TaskFields("Task", "", date, "0", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "NaN", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "Infinity", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "-1", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "1", "0.5", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "-1", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "101", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "256", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "9999999999999999999", DifficultyLevel.EASY), "progress"));
    }
    @ParameterizedTest @MethodSource("invalidFields") void invalidCreationDoesNotAllocateOrAccessStorage(TaskFields fields, String error) {
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields));
        assertTrue(output.error.fieldErrors.containsKey(error)); assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.reads); assertEquals(0, users.writes);
    }
    @Test void failedCreationRollsBackBeforeWarning() {
        users.failWrite = true;
        output.onFailure = () -> {
            assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId()); assertTrue(owner.getTasks().isEmpty());
            try (TaskFactory.CounterMemento ignored = owner.studentTaskFactory.beginCounterChange()) { }
        };
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields("Task", "1", "0")));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertEquals(0, output.successes);
    }
    @Test void creationReadFailureAndNoSessionDoNotWrite() {
        users.failRead = true;
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields("Task", "1", "0")));
        assertEquals(StorageFailure.Operation.READ, output.storage.operation); assertEquals(0, users.writes);
        session.clearUser(); users.failRead = false; output = new OutputRecorder();
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields("Task", "1", "0")));
        assertNotNull(output.error); assertEquals(0, users.writes);
    }
    @Test void editingUsesPrivateReplacementAndNeverAllocates() {
        StudentTask original = task(0);
        users.beforeWrite = () -> { assertSame(original, owner.getTask(1)); assertEquals("Original", original.getTitle()); };
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Edited", "2", "100")));
        assertNotSame(original, owner.getTask(1)); assertEquals("Original", original.getTitle()); assertEquals(100, output.edit.task.progress);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId()); assertEquals(1, owner.getTasks().size());
        owner.getTask(1).setTitle("Later"); assertEquals("Edited", output.edit.task.title);
    }
    @Test void failedEditLeavesOriginalMembershipAndCounterUntouched() {
        StudentTask original = task(30); users.failWrite = true;
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Edited", "2", "100")));
        assertSame(original, owner.getTask(1)); assertEquals(30, original.getCompletionProgress()); assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertEquals(0, output.successes);
    }
    @Test void editingDoesNotApplyCreationDefaults() {
        StudentTask original = task(0);
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Edited", "", "")));
        assertTrue(output.error.fieldErrors.containsKey("hours")); assertTrue(output.error.fieldErrors.containsKey("progress")); assertSame(original, owner.getTask(1));
        output = new OutputRecorder();
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1,
                new TaskFields("Edited", "", LocalDate.now().toString(), "1", "0", null)));
        assertTrue(output.error.fieldErrors.containsKey("difficulty")); assertEquals(0, users.writes);
    }
    @Test void managementIncludesCompletedTasksAndSupportsReopeningThem() {
        task(100); EditTaskInteractor interactor = new EditTaskInteractor(users, session, output);
        interactor.execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null)); assertEquals(100, output.list.tasks.get(0).progress);
        interactor.execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Reopened", "1", "50")));
        assertEquals(50, owner.getTask(1).getCompletionProgress());
    }
    @Test void missingEditAndDeleteDoNotWrite() {
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 5, fields("Task", "1", "0")));
        assertEquals("Task not found.", output.error.message());
        new DeleteTaskInteractor(users, session, output).execute(new DeleteTaskInputData(5)); assertEquals(0, users.writes);
    }
    @Test void failedDeletionPreservesOriginalAndSuccessfulDeletionDoesNotReuseIds() {
        StudentTask original = task(0); users.failWrite = true;
        DeleteTaskInteractor interactor = new DeleteTaskInteractor(users, session, output);
        interactor.execute(new DeleteTaskInputData(1)); assertSame(original, owner.getTask(1)); assertNotNull(output.storage);
        users.failWrite = false; interactor.execute(new DeleteTaskInputData(1));
        assertTrue(owner.getTasks().isEmpty()); assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId()); assertEquals(1, users.deletedOwner);
    }
    @Test void persistentComponentsReadCurrentSessionForEveryExecution() {
        StudentTask first = task(0);
        StudentTaskUser second = new StudentUserFactory(2).createStudentUser("other", "", Country.US);
        StudentTask secondTask = second.studentTaskFactory.createStudentTask("Other task", "", LocalDate.now()); second.addTask(secondTask);
        users.accounts.put(2, second); DeleteTaskInteractor interactor = new DeleteTaskInteractor(users, session, output);
        session.setCurrentUserUniqueId(2); interactor.execute(new DeleteTaskInputData(1));
        assertSame(first, owner.getTask(1)); assertNull(second.getTask(1)); assertEquals(2, users.deletedOwner);
    }
    @Test void logoutClearsSharedSessionWithoutStorageWrites() {
        new LogOffInteractor(session, output).execute(new LogOffInputData());
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId); assertNotNull(output.logout); assertEquals(0, users.writes);
    }
}
