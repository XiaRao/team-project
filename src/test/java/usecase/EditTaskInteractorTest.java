package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.*;
import usecase.edittask.*;
import usecase.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class EditTaskInteractorTest {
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
}
