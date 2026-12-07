package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.*;
import usecase.login.*;
import usecase.signup.*;
import usecase.createtask.*;
import usecase.edittask.*;
import usecase.deletetask.*;
import usecase.logoff.*;
import usecase.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class MutationInteractorsTest {
    FakeUsers users; FakeSession session; OutputRecorder output; StudentTaskUser owner;
    @BeforeEach void setup() {
        users = new FakeUsers(); session = new FakeSession(); output = new OutputRecorder();
        owner = new StudentUserFactory().createStudentUser("student", "password", Country.CA);
        users.accounts.put(owner.getUniqueUserId(), owner); session.setCurrentUserUniqueId(owner.getUniqueUserId());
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
    @Test void signupWriteFailureClosesMementoBeforeWarning() {
        StudentUserFactory factory = new StudentUserFactory(2); users.failWrite = true;
        output.onFailure = () -> { assertEquals(2, factory.getNextUniqueId()); try (UserFactory.CounterMemento ignored = factory.beginCounterChange()) { } };
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertFalse(users.accounts.containsKey(2));
        assertStorageFailure(StorageFailure.Operation.WRITE);
        assertNull(users.writtenUser);
        assertEquals(0, users.savedCounter);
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
    @ParameterizedTest @MethodSource("usecase.support.InteractorTestData#invalidFields") void invalidCreationDoesNotAllocateOrAccessStorage(TaskFields fields, String error) {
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
        StudentTask original = task(owner, 0);
        users.beforeWrite = () -> { assertSame(original, owner.getTask(1)); assertEquals("Original", original.getTitle()); };
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Edited", "2", "100")));
        assertNotSame(original, owner.getTask(1)); assertEquals("Original", original.getTitle()); assertEquals(100, output.edit.task.progress);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId()); assertEquals(1, owner.getTasks().size());
        owner.getTask(1).setTitle("Later"); assertEquals("Edited", output.edit.task.title);
    }
    @Test void failedEditLeavesOriginalMembershipAndCounterUntouched() {
        StudentTask original = task(owner, 30); users.failWrite = true;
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
        StudentTask original = task(owner, 0);
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1, fields("Edited", "", "")));
        assertTrue(output.error.fieldErrors.containsKey("hours")); assertTrue(output.error.fieldErrors.containsKey("progress")); assertSame(original, owner.getTask(1));
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void editingRequiresAnExplicitDifficulty() {
        StudentTask original = task(owner, 0);
        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, 1,
                new TaskFields("Edited", "", LocalDate.now().toString(), "1", "0", null)));
        assertTrue(output.error.fieldErrors.containsKey("difficulty")); assertEquals(0, users.writes);
        assertSame(original, owner.getTask(1));
        assertEquals(0, users.reads);
        assertBusinessFailure();
    }
    @Test void managementIncludesCompletedTasks() {
        task(owner, 100);
        new EditTaskInteractor(users, session, output)
                .execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null));
        assertEquals(100, output.list.tasks.get(0).progress);
        assertEquals(0, users.writes);
        assertSuccess();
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
    @Test void failedDeletionPreservesOriginalAndCounter() {
        StudentTask original = task(owner, 0); users.failWrite = true;
        DeleteTaskInteractor interactor = new DeleteTaskInteractor(users, session, output);
        interactor.execute(new DeleteTaskInputData(1)); assertSame(original, owner.getTask(1)); assertNotNull(output.storage);
        assertEquals(0, users.deletedId);
        assertStorageFailure(StorageFailure.Operation.WRITE);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, owner.getTasks().size());
        assertEquals(0, users.deletedOwner);
        assertNull(output.deletion);
    }
    @Test void persistentComponentsReadCurrentSessionForEveryExecution() {
        StudentTask first = task(owner, 0);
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
        StudentTask original = task(owner, 0);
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

    @ParameterizedTest @MethodSource("usecase.support.InteractorTestData#invalidFields")
    void invalidEditPreservesOriginalAndDoesNotAccessStorage(TaskFields input, String field) {
        StudentTask original = task(owner, 30);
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
        StudentTask original = task(owner, 30);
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
        StudentTask original = task(owner, 30);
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
        StudentTask original = task(owner, 100);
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
        task(owner, 50);
        edit.execute(new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null));

        assertEquals("Original", snapshot.title);
        assertEquals(2, output.list.tasks.size());
        assertEquals("Updated", output.list.tasks.get(0).title);
        assertEquals(0, users.writes);
        assertEquals(2, output.successes);
    }

    @Test void editingPublishesAllUpdatedFieldsOnlyAfterPersistence() {
        StudentTask original = task(owner, 30);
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
        StudentTask original = task(owner, 0);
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
        StudentTask original = task(owner, 100);
        users.failRead = true;
        new DeleteTaskInteractor(users, session, output).execute(new DeleteTaskInputData(1));

        assertSame(original, owner.getTask(1));
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }

    @Test void deletionWithoutSessionDoesNotAccessStorage() {
        StudentTask original = task(owner, 0);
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
        StudentTask original = task(owner, progress);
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

    @Test void loginAcceptsBlankCredentials() {
        StudentTaskUser blank = new StudentUserFactory(2).createStudentUser("", "", Country.US);
        users.accounts.put(2, blank);
        session.clearUser();

        new LoginInteractor(users, session, output).execute(new LoginInputData("", ""));

        assertEquals(2, session.getCurrentUserUniqueId());
        assertEquals(2, output.login.userId);
        assertEquals("", output.login.username);
        assertEquals(List.of(2), users.loadedUserIds);
        assertEquals(0, users.writes);
        assertSuccess();
    }

    @Test void signupAllocatesDistinctIdsForConsecutiveRegistrations() {
        StudentUserFactory factory = new StudentUserFactory(2);
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        interactor.execute(new SignUpInputData("first", "password", Country.CA));
        interactor.execute(new SignUpInputData("second", "password", Country.US));

        StudentTaskUser first = users.accounts.get(2);
        StudentTaskUser second = users.accounts.get(3);
        assertEquals("first", first.getUsername());
        assertEquals("second", second.getUsername());
        assertEquals(Country.CA, first.getCountryCode());
        assertEquals(Country.US, second.getCountryCode());
        assertEquals(1, first.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, second.studentTaskFactory.getNextTaskUniqueId());
        assertTrue(first.getTasks().isEmpty());
        assertTrue(second.getTasks().isEmpty());
        assertEquals(4, factory.getNextUniqueId());
        assertEquals(4, users.savedCounter);
        assertSame(second, users.writtenUser);
        assertEquals(3, output.signup.userId);
        assertEquals("second", output.signup.username);
        assertEquals(2, users.writes);
        assertEquals(2, output.successes);
        assertEquals(0, output.failures + output.storageFailures);
    }

    @Test void signupCanRetryWithTheSameUnconsumedId() {
        StudentUserFactory factory = new StudentUserFactory(2);
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        users.failWrite = true;
        interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertStorageFailure(StorageFailure.Operation.WRITE);
        assertEquals(2, factory.getNextUniqueId());
        assertFalse(users.accounts.containsKey(2));

        users.failWrite = false;
        interactor.execute(new SignUpInputData("new", "", Country.CA));

        assertEquals(2, output.signup.userId);
        assertSame(users.writtenUser, users.accounts.get(2));
        assertEquals(3, factory.getNextUniqueId());
        assertEquals(3, users.savedCounter);
        assertEquals(1, output.successes);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.failures);
    }

    @ParameterizedTest @ValueSource(ints = {0, 50, 100})
    void savesEditedProgressAndPresentsSavedFields(int progress) {
        StudentTask original = task(owner, 100);
        TaskFields input = new TaskFields(original.getTitle(), original.getDescription(),
                original.getDeadline().toString(), "10", Integer.toString(progress), original.getDifficultyLevel());

        new EditTaskInteractor(users, session, output)
                .execute(new EditTaskInputData(EditTaskInputData.Intent.SAVE, original.getUniqueTaskId(), input));

        StudentTask saved = owner.getTask(original.getUniqueTaskId());
        assertNotSame(original, saved);
        assertSame(saved, users.writtenTask);
        assertEquals(100, original.getCompletionProgress());
        assertEquals(progress, saved.getCompletionProgress());
        TaskData result = output.edit.task;
        assertEquals(saved.getUniqueTaskId(), result.taskId);
        assertEquals(saved.getUniqueUserId(), result.userId);
        assertEquals(saved.getTitle(), result.title);
        assertEquals(saved.getDescription(), result.description);
        assertEquals(saved.getDeadline(), result.deadline);
        assertEquals(saved.getEstimatedHoursToCompleteTask(), result.estimatedHours);
        assertEquals(saved.getCompletionProgress(), result.progress);
        assertEquals(saved.getDifficultyLevel(), result.difficulty);
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, users.writes);
        assertSuccess();
    }

    @Test void cannotEditAnotherUsersTask() {
        StudentTask original = task(owner, 20);
        StudentTaskUser other = new StudentUserFactory(3)
                .restoreStudentUser(2, "other", "", Country.US, List.of(), 7);
        StudentTask otherTask = task(other, 30);
        users.accounts.put(2, other);

        new EditTaskInteractor(users, session, output).execute(new EditTaskInputData(
                EditTaskInputData.Intent.SAVE, otherTask.getUniqueTaskId(), fields("Changed", "2", "50")));

        assertEquals("Task not found.", output.error.message());
        assertSame(original, owner.getTask(1));
        assertSame(otherTask, other.getTask(7));
        assertEquals(30, otherTask.getCompletionProgress());
        assertEquals(0, users.writes);
        assertNull(users.writtenTask);
        assertBusinessFailure();
    }

    @Test void deletesOnlyTheSelectedTaskAndPresentsItsIds() {
        StudentTask selected = task(owner, 0);
        StudentTask remaining = task(owner, 0);
        StudentTaskUser other = new StudentUserFactory(2).createStudentUser("other", "", Country.US);
        StudentTask otherTask = task(other, 0);
        users.accounts.put(2, other);

        new DeleteTaskInteractor(users, session, output)
                .execute(new DeleteTaskInputData(selected.getUniqueTaskId()));

        assertNull(owner.getTask(selected.getUniqueTaskId()));
        assertSame(remaining, owner.getTask(remaining.getUniqueTaskId()));
        assertSame(otherTask, other.getTask(selected.getUniqueTaskId()));
        assertEquals(1, users.deletedOwner);
        assertEquals(selected.getUniqueTaskId(), users.deletedId);
        assertEquals(1, output.deletion.userId);
        assertEquals(selected.getUniqueTaskId(), output.deletion.taskId);
        assertEquals(3, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, users.writes);
        assertSuccess();
    }

    @Test void cannotDeleteAnotherUsersTask() {
        StudentTask original = task(owner, 0);
        StudentTaskUser other = new StudentUserFactory(3)
                .restoreStudentUser(2, "other", "", Country.US, List.of(), 7);
        StudentTask otherTask = task(other, 0);
        users.accounts.put(2, other);

        new DeleteTaskInteractor(users, session, output)
                .execute(new DeleteTaskInputData(otherTask.getUniqueTaskId()));

        assertEquals("Task not found.", output.error.message());
        assertSame(original, owner.getTask(1));
        assertSame(otherTask, other.getTask(7));
        assertEquals(0, users.writes);
        assertEquals(0, users.deletedId);
        assertBusinessFailure();
    }

    @Test void reportsFailureForRepeatedDeletion() {
        StudentTask selected = task(owner, 0);
        StudentTask remaining = task(owner, 0);
        DeleteTaskInteractor interactor = new DeleteTaskInteractor(users, session, output);
        interactor.execute(new DeleteTaskInputData(selected.getUniqueTaskId()));
        interactor.execute(new DeleteTaskInputData(selected.getUniqueTaskId()));

        assertEquals("Task not found.", output.error.message());
        assertNull(owner.getTask(selected.getUniqueTaskId()));
        assertSame(remaining, owner.getTask(remaining.getUniqueTaskId()));
        assertEquals(3, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, users.writes);
        assertEquals(1, output.successes);
        assertEquals(1, output.failures);
        assertEquals(0, output.storageFailures);
    }

    @Test void logoutWithoutActiveSessionStillReportsSuccess() {
        session.clearUser();

        new LogOffInteractor(session, output).execute(new LogOffInputData());

        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        assertEquals("You are now logged off.", output.logout.confirmation);
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertSuccess();
    }
}
