package use_case.edit_task;

import data_access.InMemoryTaskDataAccess;
import entity.DifficultyLevel;
import entity.StudentTask;
import entity.StudentTaskFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EditTaskInteractorTest {
    private static final int USER_ID = 7;
    private static final int TASK_ID = 3;
    private static final LocalDate DEADLINE = LocalDate.of(2026, 12, 10);

    private final StudentTaskFactory taskFactory = new StudentTaskFactory(TASK_ID, USER_ID);
    private final StudentTask original = taskFactory.createStudentTask(
            "CSC207 assignment", "Write tests", DEADLINE, 4.5, (byte) 20, DifficultyLevel.AVERAGE);
    private final InMemoryTaskDataAccess dao = new InMemoryTaskDataAccess(List.of(original));
    private final RecordingPresenter presenter = new RecordingPresenter();
    private final EditTaskInteractor interactor = new EditTaskInteractor(dao, presenter);

    private EditTaskInputData editProgress(int userId, int taskId, int progress) {
        return new EditTaskInputData(taskId, userId, original.getTitle(), original.getDescription(),
                original.getDeadline(), original.getEstimatedHoursToCompleteTask(),
                progress, original.getDifficultyLevel());
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 0, 100})
    void savesEditedProgressAndPresentsSavedFields(int progress) {
        interactor.execute(editProgress(USER_ID, TASK_ID, progress));

        StudentTask saved = dao.findById(USER_ID, TASK_ID).orElseThrow();
        assertEquals(progress, saved.getCompletionProgress());
        assertEquals(TASK_ID, saved.getUniqueTaskId());
        assertEquals(USER_ID, saved.getUniqueUserId());
        assertEquals("CSC207 assignment", saved.getTitle());
        assertEquals("Write tests", saved.getDescription());
        assertEquals(DEADLINE, saved.getDeadline());
        assertEquals(4.5, saved.getEstimatedHoursToCompleteTask());
        assertEquals(DifficultyLevel.AVERAGE, saved.getDifficultyLevel());

        assertNull(presenter.error);
        EditTaskOutputData result = presenter.result;
        assertNotNull(result);
        assertEquals(saved.getUniqueTaskId(), result.getUniqueTaskId());
        assertEquals(saved.getUniqueUserId(), result.getUniqueUserId());
        assertEquals(saved.getTitle(), result.getTitle());
        assertEquals(saved.getDescription(), result.getDescription());
        assertEquals(saved.getDeadline(), result.getDeadline());
        assertEquals(saved.getEstimatedHoursToCompleteTask(), result.getEstimatedHoursToCompleteTask());
        assertEquals(saved.getCompletionProgress(), result.getCompletionProgress());
        assertEquals(saved.getDifficultyLevel(), result.getDifficultyLevel());
    }

    @Test
    void savesAllFieldsWithoutChangingIdsOrAllocatingANewId() {
        LocalDate newDeadline = DEADLINE.plusDays(2);
        interactor.execute(new EditTaskInputData(TASK_ID, USER_ID, "Updated title", "",
                newDeadline, 8.0, 75, DifficultyLevel.DIFFICULT));

        StudentTask saved = dao.findById(USER_ID, TASK_ID).orElseThrow();
        assertNotSame(original, saved);
        assertEquals(TASK_ID, saved.getUniqueTaskId());
        assertEquals(USER_ID, saved.getUniqueUserId());
        assertEquals("Updated title", saved.getTitle());
        assertEquals("", saved.getDescription());
        assertEquals(newDeadline, saved.getDeadline());
        assertEquals(8.0, saved.getEstimatedHoursToCompleteTask());
        assertEquals(75, saved.getCompletionProgress());
        assertEquals(DifficultyLevel.DIFFICULT, saved.getDifficultyLevel());
        assertNull(presenter.error);
        assertNotNull(presenter.result);
        assertEquals(DifficultyLevel.DIFFICULT, presenter.result.getDifficultyLevel());

        assertEquals("CSC207 assignment", original.getTitle());
        assertEquals(20, original.getCompletionProgress());
        StudentTask next = taskFactory.createStudentTask("Next task", "", DEADLINE,
                1.0, (byte) 0, DifficultyLevel.EASY);
        assertEquals(TASK_ID + 1, next.getUniqueTaskId());
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rejectsMissingTitle(String title) {
        interactor.execute(new EditTaskInputData(TASK_ID, USER_ID, title, original.getDescription(),
                DEADLINE, 4.5, 20, DifficultyLevel.AVERAGE));
        assertRejectedWithoutChanges("Task title cannot be empty.");
    }

    @Test
    void rejectsNullDescription() {
        interactor.execute(new EditTaskInputData(TASK_ID, USER_ID, "Updated title", null,
                DEADLINE, 4.5, 20, DifficultyLevel.AVERAGE));
        assertRejectedWithoutChanges("Task description cannot be null.");
    }

    @Test
    void rejectsNullDifficulty() {
        interactor.execute(new EditTaskInputData(TASK_ID, USER_ID, "Updated title", "",
                DEADLINE, 4.5, 20, null));
        assertRejectedWithoutChanges("Difficulty level is not valid.");
    }

    @Test
    void rejectsMissingDeadline() {
        interactor.execute(new EditTaskInputData(TASK_ID, USER_ID, "Updated title", "",
                null, 4.5, 20, DifficultyLevel.AVERAGE));
        assertRejectedWithoutChanges("Deadline is required.");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1.0, 0.0, Double.NaN, Double.POSITIVE_INFINITY})
    void rejectsInvalidHours(double hours) {
        interactor.execute(new EditTaskInputData(TASK_ID, USER_ID, "Updated title", "",
                DEADLINE, hours, 20, DifficultyLevel.AVERAGE));
        assertRejectedWithoutChanges("Estimated hours to complete task should be finite and positive.");
    }

    private void assertRejectedWithoutChanges(String message) {
        assertEquals(message, presenter.error);
        assertNull(presenter.result);
        assertSame(original, dao.findById(USER_ID, TASK_ID).orElseThrow());
        assertEquals("CSC207 assignment", original.getTitle());
        assertEquals("Write tests", original.getDescription());
        assertEquals(DEADLINE, original.getDeadline());
        assertEquals(4.5, original.getEstimatedHoursToCompleteTask());
        assertEquals(20, original.getCompletionProgress());
        assertEquals(DifficultyLevel.AVERAGE, original.getDifficultyLevel());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 101, 256})
    void rejectsInvalidProgressBeforeConvertingToByte(int progress) {
        interactor.execute(editProgress(USER_ID, TASK_ID, progress));

        assertEquals("Completion progress must be an integer between 0 and 100.", presenter.error);
        assertNull(presenter.result);
        assertEquals(20, dao.findById(USER_ID, TASK_ID).orElseThrow().getCompletionProgress());
    }

    @Test
    void reportsMissingTask() {
        int missingTaskId = TASK_ID + 1;
        interactor.execute(editProgress(USER_ID, missingTaskId, 50));

        assertEquals("Task not found.", presenter.error);
        assertNull(presenter.result);
        assertTrue(dao.findById(USER_ID, missingTaskId).isEmpty());
        assertEquals(20, dao.findById(USER_ID, TASK_ID).orElseThrow().getCompletionProgress());
    }

    @Test
    void cannotEditAnotherUsersTask() {
        interactor.execute(editProgress(USER_ID + 1, TASK_ID, 50));

        assertEquals("Task not found.", presenter.error);
        assertNull(presenter.result);
        assertEquals(20, dao.findById(USER_ID, TASK_ID).orElseThrow().getCompletionProgress());
    }

    @Test
    void reportsFailureWhenDaoCannotSave() {
        InMemoryTaskDataAccess rejectingDao = new InMemoryTaskDataAccess(List.of(original)) {
            @Override
            public boolean update(StudentTask updatedTask) {
                return false;
            }
        };
        EditTaskInteractor edit = new EditTaskInteractor(rejectingDao, presenter);

        edit.execute(new EditTaskInputData(TASK_ID, USER_ID, "Updated title", "",
                DEADLINE.plusDays(2), 8.0, 50, DifficultyLevel.DIFFICULT));

        assertEquals("Task could not be updated.", presenter.error);
        assertNull(presenter.result);
        assertSame(original, rejectingDao.findById(USER_ID, TASK_ID).orElseThrow());
        assertEquals("CSC207 assignment", original.getTitle());
        assertEquals("Write tests", original.getDescription());
        assertEquals(DEADLINE, original.getDeadline());
        assertEquals(4.5, original.getEstimatedHoursToCompleteTask());
        assertEquals(20, original.getCompletionProgress());
        assertEquals(DifficultyLevel.AVERAGE, original.getDifficultyLevel());
    }

    private static class RecordingPresenter implements EditTaskOutputBoundary {
        private EditTaskOutputData result;
        private String error;

        @Override
        public void prepareSuccessView(EditTaskOutputData outputData) {
            result = outputData;
        }

        @Override
        public void prepareFailView(String message) {
            error = message;
        }
    }
}
