package use_case;
import entity.*;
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
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;
class MutationInteractorsTest {
    FakeUsers users; FakeSession session; OutputRecorder output; StudentTaskUser owner;
    @BeforeEach void setup() {
        users = new FakeUsers(); session = new FakeSession(); output = new OutputRecorder();
        owner = new StudentUserFactory().createStudentUser("student", "password", Country.CA);
        users.accounts.put(owner.getUniqueUserId(), owner); session.setCurrentUserUniqueId(owner.getUniqueUserId());
    }
    TaskFields fields(String title, String hours, String progress) { return new TaskFields(title, "", LocalDate.now().plusDays(4).toString(), hours, progress, DifficultyLevel.AVERAGE); }
    StudentTask task(int progress) {
        StudentTask task = owner.studentTaskFactory.createStudentTask("Original", "description", LocalDate.now(), 10, (byte) progress, DifficultyLevel.DIFFICULT);
        owner.addTask(task); return task;
    }
    void assertBusinessFailure() {
        assertEquals(1, output.failures);
        assertEquals(0, output.storageFailures);
        assertEquals(0, output.successes);
    }
    void assertStorageFailure(StorageFailure.Operation operation) {
        assertEquals(operation, output.storage.operation);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.failures);
        assertEquals(0, output.successes);
    }
    void assertSuccess() {
        assertEquals(1, output.successes);
        assertEquals(0, output.failures);
        assertEquals(0, output.storageFailures);
    }
    @Test void loginPublishesOnlyAfterRestorationAndUpdatesTheSharedSession() {
        output.onSuccess = () -> assertEquals(1, session.getCurrentUserUniqueId());
        session.clearUser(); new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertEquals(1, session.getCurrentUserUniqueId()); assertEquals(1, output.login.userId); assertEquals(0, users.writes);
        assertEquals("student", output.login.username);
        assertEquals("You are now logged in.", output.login.confirmation);
        assertEquals(List.of(1), users.loadedUserIds);
        assertSuccess();
    }
    @ParameterizedTest @CsvSource({"student, wrong", "missing, password"})
    void badCredentialsPreserveSession(String username, String password) {
        session.setCurrentUserUniqueId(99); new LoginInteractor(users, session, output).execute(new LoginInputData(username, password));
        assertEquals(99, session.getCurrentUserUniqueId()); assertEquals("Invalid username or password.", output.error.message()); assertEquals(0, output.successes);
        assertTrue(users.loadedUserIds.isEmpty());
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void restorationFailureDoesNotPartiallyLogIn() {
        session.clearUser(); users.failLoad = true;
        new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId); assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }
    @Test void loginReadFailurePreservesPreviousSession() {
        session.setCurrentUserUniqueId(99); users.failRead = true;
        new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertEquals(99, session.getCurrentUserUniqueId()); assertNotNull(output.storage);
        assertTrue(users.loadedUserIds.isEmpty());
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }
    @Test void signupAcceptsBlankCredentialsWithoutLoggingIn() {
        session.clearUser(); StudentUserFactory factory = new StudentUserFactory(2);
        users.beforeWrite = () -> assertEquals(2, factory.getNextUniqueId());
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("", "", Country.US));
        assertEquals(2, output.signup.userId); assertEquals(3, factory.getNextUniqueId()); assertEquals(3, users.savedCounter);
        assertEquals(1, users.writtenUser.studentTaskFactory.getNextTaskUniqueId()); assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        assertEquals("", users.writtenUser.getUsername());
        assertEquals("", users.writtenUser.getPassword());
        assertEquals(Country.US, users.writtenUser.getCountryCode());
        assertTrue(users.writtenUser.getTasks().isEmpty());
        assertEquals("Account created successfully.", output.signup.confirmation);
        assertSuccess();
    }
    @Test void signupRejectsDuplicateBeforeAllocating() {
        StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("student", "other", Country.CA));
        assertEquals("Username already exists.", output.error.message()); assertEquals(2, factory.getNextUniqueId()); assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void signupMissingCountryDoesNotReadOrAllocate() {
        StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", null));
        assertTrue(output.error.fieldErrors.containsKey("country")); assertEquals(0, users.reads); assertEquals(2, factory.getNextUniqueId());
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void signupWriteFailureClosesMementoBeforeWarningAndAllowsRetry() {
        StudentUserFactory factory = new StudentUserFactory(2); users.failWrite = true;
        output.onFailure = () -> { assertEquals(2, factory.getNextUniqueId()); try (UserFactory.CounterMemento ignored = factory.beginCounterChange()) { } };
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertFalse(users.accounts.containsKey(2));
        assertStorageFailure(StorageFailure.Operation.WRITE);
        assertNull(users.writtenUser);
        assertEquals(0, users.savedCounter);
        users.failWrite = false; interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(2, output.signup.userId);
        assertEquals(3, factory.getNextUniqueId());
        assertEquals(1, output.successes);
        assertEquals(1, output.storageFailures);
    }
    @Test void signupReadFailureDoesNotWriteOrAllocate() {
        users.failRead = true; StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(2, factory.getNextUniqueId()); assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }
    @Test void signupExhaustionClosesCounterBeforeReportingFailure() {
        StudentUserFactory factory = new StudentUserFactory(Integer.MAX_VALUE);
        output.onFailure = () -> {
            try (UserFactory.CounterMemento ignored = factory.beginCounterChange()) { }
        };
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", Country.CA));
        assertNotNull(output.error); assertEquals(0, users.writes);
        assertEquals(Integer.MAX_VALUE, factory.getNextUniqueId());
        assertBusinessFailure();
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\t"})
    void creationDefaultsAndPublicationAreTransactional(String omitted) {
        users.beforeWrite = () -> { assertTrue(owner.getTasks().isEmpty()); assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId()); };
        output.onSuccess = () -> {
            assertSame(users.writtenTask, owner.getTask(1));
            assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        };
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(new TaskFields("Task", "", LocalDate.now().toString(), omitted, omitted, null)));
        assertEquals(10, output.create.task.estimatedHours); assertEquals(0, output.create.task.progress); assertEquals(DifficultyLevel.AVERAGE, output.create.task.difficulty);
        assertEquals(2, users.savedCounter); assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId()); assertSame(users.writtenTask, owner.getTask(1));
        assertEquals(1, output.create.task.userId);
        assertEquals(1, output.create.task.taskId);
        assertEquals("Task created successfully.", output.create.confirmation);
        assertEquals(1, users.reads);
        assertEquals(1, users.writes);
        assertSuccess();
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
            Arguments.of(new TaskFields("Task", "", "", "1", "0", DifficultyLevel.EASY), "deadline"),
            Arguments.of(new TaskFields("Task", "", date, "0", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "NaN", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "Infinity", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "-1", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "abc", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "1", "0.5", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "-1", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "101", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "256", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "9999999999999999999", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "abc", DifficultyLevel.EASY), "progress"),
            Arguments.of(null, "general"));
    }
    @ParameterizedTest @MethodSource("invalidFields") void invalidCreationDoesNotAllocateOrAccessStorage(TaskFields fields, String error) {
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields));
        assertTrue(output.error.fieldErrors.containsKey(error)); assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.reads); assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void failedCreationRollsBackBeforeWarning() {
        users.failWrite = true;
        output.onFailure = () -> {
            assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId()); assertTrue(owner.getTasks().isEmpty());
            try (TaskFactory.CounterMemento ignored = owner.studentTaskFactory.beginCounterChange()) { }
        };
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields("Task", "1", "0")));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertEquals(0, output.successes);
        assertNull(users.writtenTask);
        assertEquals(0, users.savedCounter);
        assertStorageFailure(StorageFailure.Operation.WRITE);
    }
    @Test void creationReadFailureDoesNotWriteOrAllocate() {
        users.failRead = true;
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields("Task", "1", "0")));
        assertEquals(StorageFailure.Operation.READ, output.storage.operation); assertEquals(0, users.writes);
        assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId());
        assertStorageFailure(StorageFailure.Operation.READ);
    }
    @Test void creationWithoutSessionDoesNotReadOrWrite() {
        session.clearUser();
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(fields("Task", "1", "0")));
        assertNotNull(output.error); assertEquals(0, users.writes);
        assertEquals(0, users.reads);
        assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId());
        assertBusinessFailure();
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
        assertEquals("Original", original.getTitle());
        assertEquals("description", original.getDescription());
        assertEquals(10, original.getEstimatedHoursToCompleteTask());
        assertEquals(DifficultyLevel.DIFFICULT, original.getDifficultyLevel());
        assertEquals(1, owner.getTasks().size());
        assertNull(users.writtenTask);
        assertStorageFailure(StorageFailure.Operation.WRITE);
    }
    @Test void editingDoesNotApplyCreationDefaults() {
        StudentTask original = task(0);
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Edited", "", "")));
        assertTrue(output.error.fieldErrors.containsKey("hours")); assertTrue(output.error.fieldErrors.containsKey("progress")); assertSame(original, owner.getTask(1));
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void editingRequiresAnExplicitDifficulty() {
        StudentTask original = task(0);
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1,
                new TaskFields("Edited", "", LocalDate.now().toString(), "1", "0", null)));
        assertTrue(output.error.fieldErrors.containsKey("difficulty")); assertEquals(0, users.writes);
        assertSame(original, owner.getTask(1));
        assertEquals(0, users.reads);
        assertBusinessFailure();
    }
    @Test void managementIncludesCompletedTasksAndSupportsReopeningThem() {
        task(100); EditTaskInteractor interactor = new EditTaskInteractor(users, session, output);
        interactor.execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null)); assertEquals(100, output.list.tasks.get(0).progress);
        interactor.execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Reopened", "1", "50")));
        assertEquals(50, owner.getTask(1).getCompletionProgress());
    }
    @Test void missingEditDoesNotWrite() {
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 5, fields("Task", "1", "0")));
        assertEquals("Task not found.", output.error.message());
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void missingDeleteDoesNotWrite() {
        new DeleteTaskInteractor(users, session, output).execute(new DeleteTaskInputData(5));
        assertEquals("Task not found.", output.error.message());
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void failedDeletionPreservesOriginalAndSuccessfulDeletionDoesNotReuseIds() {
        StudentTask original = task(0); users.failWrite = true;
        DeleteTaskInteractor interactor = new DeleteTaskInteractor(users, session, output);
        interactor.execute(new DeleteTaskInputData(1)); assertSame(original, owner.getTask(1)); assertNotNull(output.storage);
        assertEquals(0, users.deletedId);
        assertStorageFailure(StorageFailure.Operation.WRITE);
        users.failWrite = false; interactor.execute(new DeleteTaskInputData(1));
        assertTrue(owner.getTasks().isEmpty()); assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId()); assertEquals(1, users.deletedOwner);
        assertEquals(1, output.deletion.userId);
        assertEquals(1, output.deletion.taskId);
        assertEquals("Task deleted successfully.", output.deletion.confirmation);
        assertEquals(1, output.successes);
    }
    @Test void persistentComponentsReadCurrentSessionForEveryExecution() {
        StudentTask first = task(0);
        StudentTaskUser second = new StudentUserFactory(2).createStudentUser("other", "", Country.US);
        StudentTask secondTask = second.studentTaskFactory.createStudentTask("Other task", "", LocalDate.now()); second.addTask(secondTask);
        users.accounts.put(2, second); DeleteTaskInteractor interactor = new DeleteTaskInteractor(users, session, output);
        interactor.execute(new DeleteTaskInputData(1));
        assertNull(owner.getTask(1));
        assertSame(secondTask, second.getTask(1));
        assertEquals(1, users.deletedOwner);
        session.setCurrentUserUniqueId(2); interactor.execute(new DeleteTaskInputData(1));
        assertNull(owner.getTask(first.getUniqueTaskId())); assertNull(second.getTask(1)); assertEquals(2, users.deletedOwner);
        assertEquals(List.of(1, 2), users.loadedUserIds);
        assertEquals(2, output.successes);
    }
    @Test void logoutClearsSharedSessionWithoutStorageWrites() {
        StudentTask original = task(0);
        output.onSuccess = () -> assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        new LogOffInteractor(session, output).execute(new LogOffInputData());
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId); assertNotNull(output.logout); assertEquals(0, users.writes);
        assertEquals("You are now logged off.", output.logout.confirmation);
        assertSame(original, owner.getTask(1));
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.reads);
        assertSuccess();
    }

    @Test void loginCanReuseTheSameInteractorForDifferentAccountsWithoutAllocatingIds() {
        StudentUserFactory factory = new StudentUserFactory(8);
        StudentTaskUser restored = factory.restoreStudentUser(7, "returning", "secret", Country.US, List.of(), 12);
        StudentTask saved = restored.studentTaskFactory.restoreStudentTask(9, "Saved", "details",
                LocalDate.of(2026, 12, 1), 3.5, (byte) 40, DifficultyLevel.EASY);
        restored.addTask(saved);
        users.accounts.put(7, restored);
        LoginInteractor login = new LoginInteractor(users, session, output);

        login.execute(new LoginInputData("student", "password"));
        login.execute(new LoginInputData("returning", "secret"));

        assertEquals(7, session.getCurrentUserUniqueId());
        assertEquals(7, output.login.userId);
        assertEquals("returning", output.login.username);
        assertEquals(List.of(1, 7), users.loadedUserIds);
        assertEquals(Country.US, restored.getCountryCode());
        assertSame(saved, restored.getTask(9));
        assertEquals(12, restored.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(8, factory.getNextUniqueId());
        assertEquals(0, users.writes);
        assertEquals(2, output.successes);
        assertEquals(0, output.failures + output.storageFailures);
    }

    @Test void signupPreservesSuppliedCredentialsAndPublishesAfterCounterCommit() {
        StudentUserFactory factory = new StudentUserFactory(2);
        users.beforeWrite = () -> {
            assertFalse(users.accounts.containsKey(2));
            assertEquals(2, factory.getNextUniqueId());
        };
        output.onSuccess = () -> {
            assertEquals(3, factory.getNextUniqueId());
            assertSame(users.writtenUser, users.accounts.get(2));
        };

        new SignUpInteractor(users, factory, output)
                .execute(new SignUpInputData(" new student ", " secret ", Country.US));

        assertEquals(" new student ", users.writtenUser.getUsername());
        assertEquals(" secret ", users.writtenUser.getPassword());
        assertEquals(Country.US, users.writtenUser.getCountryCode());
        assertEquals(" new student ", output.signup.username);
        assertEquals(3, users.savedCounter);
        assertEquals(1, session.getCurrentUserUniqueId());
        assertSuccess();
    }

    @Test void creationExhaustionClosesCounterBeforeReportingFailure() {
        owner = new StudentUserFactory(2).restoreStudentUser(1, "student", "password",
                Country.CA, List.of(), Integer.MAX_VALUE);
        users.accounts.put(1, owner);
        output.onFailure = () -> {
            try (TaskFactory.CounterMemento ignored = owner.studentTaskFactory.beginCounterChange()) { }
        };

        new CreateTaskInteractor(users, session, output)
                .execute(new CreateTaskInputData(fields("Task", "1", "0")));

        assertEquals(Integer.MAX_VALUE, owner.studentTaskFactory.getNextTaskUniqueId());
        assertTrue(owner.getTasks().isEmpty());
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }

    @Test void failedCreationCanRetryWithTheSameUnconsumedId() {
        CreateTaskInteractor create = new CreateTaskInteractor(users, session, output);
        users.failWrite = true;
        create.execute(new CreateTaskInputData(fields("Rejected", "1", "0")));
        assertStorageFailure(StorageFailure.Operation.WRITE);
        assertTrue(owner.getTasks().isEmpty());

        users.failWrite = false;
        create.execute(new CreateTaskInputData(fields("Saved", "2", "25")));

        assertEquals(1, output.create.task.taskId);
        assertEquals("Saved", output.create.task.title);
        assertEquals(25, output.create.task.progress);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(2, users.savedCounter);
        assertEquals(1, output.successes);
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 99, 100})
    void creationPreservesAllSuppliedFields(int progress) {
        LocalDate deadline = LocalDate.of(2026, 1, 2);
        new CreateTaskInteractor(users, session, output).execute(new CreateTaskInputData(
                new TaskFields("Supplied", "Details", deadline.toString(), "2.75",
                        Integer.toString(progress), DifficultyLevel.DIFFICULT)));

        TaskData result = output.create.task;
        assertEquals(1, result.taskId);
        assertEquals(1, result.userId);
        assertEquals("Supplied", result.title);
        assertEquals("Details", result.description);
        assertEquals(deadline, result.deadline);
        assertEquals(2.75, result.estimatedHours);
        assertEquals(progress, result.progress);
        assertEquals(DifficultyLevel.DIFFICULT, result.difficulty);
        owner.getTask(1).setTitle("Later change");
        assertEquals("Supplied", result.title);
        assertSuccess();
    }

    @Test void creationReadsCurrentSessionAndUsesEachAccountsOwnCounter() {
        StudentTaskUser second = new StudentUserFactory(3).restoreStudentUser(2, "other", "",
                Country.US, List.of(), 7);
        users.accounts.put(2, second);
        CreateTaskInteractor create = new CreateTaskInteractor(users, session, output);
        create.execute(new CreateTaskInputData(fields("First", "1", "0")));

        session.setCurrentUserUniqueId(2);
        create.execute(new CreateTaskInputData(fields("Second", "2", "50")));

        assertEquals("First", owner.getTask(1).getTitle());
        assertEquals("Second", second.getTask(7).getTitle());
        assertEquals(2, output.create.task.userId);
        assertEquals(7, output.create.task.taskId);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(8, second.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(8, users.savedCounter);
        assertEquals(List.of(1, 2), users.loadedUserIds);
        assertEquals(2, output.successes);
    }

    @ParameterizedTest @MethodSource("invalidFields")
    void invalidEditPreservesOriginalAndDoesNotAccessStorage(TaskFields input, String field) {
        StudentTask original = task(30);
        new EditTaskInteractor(users, session, output)
                .execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, input));

        assertTrue(output.error.fieldErrors.containsKey(field));
        assertSame(original, owner.getTask(1));
        assertEquals("Original", original.getTitle());
        assertEquals(30, original.getCompletionProgress());
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }

    @ParameterizedTest @EnumSource(EditTaskInputData.Intent.class)
    void editReadFailureDoesNotPublishAListOrMutateTasks(EditTaskInputData.Intent intent) {
        StudentTask original = task(30);
        users.failRead = true;
        new EditTaskInteractor(users, session, output)
                .execute(new EditTaskInputData(intent, 1, fields("Changed", "2", "60")));

        assertSame(original, owner.getTask(1));
        assertEquals("Original", original.getTitle());
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }

    @ParameterizedTest @EnumSource(EditTaskInputData.Intent.class)
    void editWithoutSessionDoesNotAccessStorage(EditTaskInputData.Intent intent) {
        StudentTask original = task(30);
        session.clearUser();
        new EditTaskInteractor(users, session, output)
                .execute(new EditTaskInputData(intent, 1, fields("Changed", "2", "60")));

        assertEquals("Please log in first.", output.error.message());
        assertSame(original, owner.getTask(1));
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }

    @Test void managementCanLoadAnEmptyTaskList() {
        new EditTaskInteractor(users, session, output)
                .execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null));

        assertTrue(output.list.tasks.isEmpty());
        assertEquals(List.of(1), users.loadedUserIds);
        assertEquals(0, users.writes);
        assertSuccess();
    }

    @Test void managementReturnsFieldSnapshotsAndRetrievesLatestDataOnReopening() {
        StudentTask original = task(100);
        EditTaskInteractor edit = new EditTaskInteractor(users, session, output);
        edit.execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null));
        TaskData snapshot = output.list.tasks.get(0);
        assertEquals(1, snapshot.taskId);
        assertEquals(1, snapshot.userId);
        assertEquals("Original", snapshot.title);
        assertEquals("description", snapshot.description);
        assertEquals(original.getDeadline(), snapshot.deadline);
        assertEquals(10, snapshot.estimatedHours);
        assertEquals(100, snapshot.progress);
        assertEquals(DifficultyLevel.DIFFICULT, snapshot.difficulty);

        original.setTitle("Updated");
        task(50);
        edit.execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null));

        assertEquals("Original", snapshot.title);
        assertEquals(2, output.list.tasks.size());
        assertEquals("Updated", output.list.tasks.get(0).title);
        assertEquals(0, users.writes);
        assertEquals(2, output.successes);
    }

    @Test void editingPublishesAllUpdatedFieldsOnlyAfterPersistence() {
        StudentTask original = task(30);
        LocalDate deadline = LocalDate.of(2026, 1, 2);
        users.beforeWrite = () -> {
            assertSame(original, owner.getTask(1));
            assertEquals(30, original.getCompletionProgress());
        };
        output.onSuccess = () -> assertSame(users.writtenTask, owner.getTask(1));

        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(
                EditTaskInputData.Intent.SAVE, 1, new TaskFields("Edited", "New details",
                        deadline.toString(), "2.75", "0", DifficultyLevel.EASY)));

        TaskData result = output.edit.task;
        assertEquals(1, result.userId);
        assertEquals(1, result.taskId);
        assertEquals("Edited", result.title);
        assertEquals("New details", result.description);
        assertEquals(deadline, result.deadline);
        assertEquals(2.75, result.estimatedHours);
        assertEquals(0, result.progress);
        assertEquals(DifficultyLevel.EASY, result.difficulty);
        assertEquals("Task saved successfully.", output.edit.confirmation);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, users.reads, "Success must not perform a fallible follow-up read");
        assertSuccess();
    }

    @Test void editingAndLoadingUseCurrentAccountEvenWhenTaskIdsOverlap() {
        StudentTask original = task(0);
        StudentTaskUser second = new StudentUserFactory(2).createStudentUser("other", "", Country.US);
        StudentTask secondTask = second.studentTaskFactory.createStudentTask("Other", "", LocalDate.now());
        second.addTask(secondTask);
        users.accounts.put(2, second);
        EditTaskInteractor edit = new EditTaskInteractor(users, session, output);
        edit.execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("First edited", "1", "10")));
        assertSame(secondTask, second.getTask(1));
        assertNotSame(original, owner.getTask(1));

        session.setCurrentUserUniqueId(2);
        edit.execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null));
        assertEquals(1, output.list.tasks.size());
        assertEquals(2, output.list.tasks.get(0).userId);
        assertEquals("Other", output.list.tasks.get(0).title);
        edit.execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Second edited", "2", "20")));

        assertEquals("First edited", owner.getTask(1).getTitle());
        assertEquals("Second edited", second.getTask(1).getTitle());
        assertEquals(2, output.edit.task.userId);
        assertEquals(List.of(1, 2, 2), users.loadedUserIds);
        assertEquals(3, output.successes);
    }

    @Test void deletionReadFailurePreservesTaskAndCounter() {
        StudentTask original = task(100);
        users.failRead = true;
        new DeleteTaskInteractor(users, session, output).execute(new DeleteTaskInputData(1));

        assertSame(original, owner.getTask(1));
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }

    @Test void deletionWithoutSessionDoesNotAccessStorage() {
        StudentTask original = task(0);
        session.clearUser();
        new DeleteTaskInteractor(users, session, output).execute(new DeleteTaskInputData(1));

        assertSame(original, owner.getTask(1));
        assertEquals("Please log in first.", output.error.message());
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }

    @ParameterizedTest @ValueSource(ints = {0, 100})
    void deletionPublishesOnlyAfterPersistenceAndDoesNotReload(int progress) {
        StudentTask original = task(progress);
        users.beforeWrite = () -> assertSame(original, owner.getTask(1));
        output.onSuccess = () -> assertNull(owner.getTask(1));

        new DeleteTaskInteractor(users, session, output).execute(new DeleteTaskInputData(1));

        assertEquals(1, output.deletion.userId);
        assertEquals(1, output.deletion.taskId);
        assertEquals(1, users.deletedOwner);
        assertEquals(1, users.deletedId);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, users.reads, "Success must not perform a fallible follow-up read");
        assertEquals(1, users.writes);
        assertSuccess();
    }
}
