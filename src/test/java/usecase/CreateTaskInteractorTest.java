package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.*;
import usecase.createtask.*;
import usecase.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class CreateTaskInteractorTest {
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
}
