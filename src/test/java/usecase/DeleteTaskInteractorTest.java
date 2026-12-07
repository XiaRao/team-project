package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.*;
import usecase.deletetask.*;
import usecase.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class DeleteTaskInteractorTest {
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
}
