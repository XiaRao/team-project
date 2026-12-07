package use_case.delete_task;

import data_access.InMemoryTaskDataAccess;
import entity.DifficultyLevel;
import entity.StudentTask;
import entity.StudentTaskFactory;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeleteTaskInteractorTest {
    private static final int USER_ID = 7;
    private static final int OTHER_USER_ID = 8;
    private final StudentTaskFactory factory = new StudentTaskFactory(1, USER_ID);
    private final StudentTask selected = task(factory, "Selected task");
    private final StudentTask remaining = task(factory, "Another task");
    private final StudentTask otherUsersTask = task(new StudentTaskFactory(1, OTHER_USER_ID), "Other user's task");
    private final InMemoryTaskDataAccess dao =
            new InMemoryTaskDataAccess(List.of(selected, remaining, otherUsersTask));
    private final RecordingPresenter presenter = new RecordingPresenter();
    private final DeleteTaskInteractor interactor = new DeleteTaskInteractor(dao, presenter);

    private static StudentTask task(StudentTaskFactory factory, String title) {
        return factory.createStudentTask(title, "", LocalDate.of(2026, 12, 10),
                2.0, (byte) 0, DifficultyLevel.AVERAGE);
    }

    @Test
    void deletesOnlyTheSelectedTaskAndPresentsItsIds() {
        interactor.execute(new DeleteTaskInputData(selected.getUniqueTaskId(), USER_ID));

        assertTrue(dao.findById(USER_ID, selected.getUniqueTaskId()).isEmpty());
        assertSame(remaining, dao.findById(USER_ID, remaining.getUniqueTaskId()).orElseThrow());
        // Different users can have the same task ID.
        assertSame(otherUsersTask, dao.findById(OTHER_USER_ID, selected.getUniqueTaskId()).orElseThrow());
        assertEquals(1, presenter.successCalls);
        assertEquals(0, presenter.failureCalls);
        assertNotNull(presenter.result);
        assertEquals(USER_ID, presenter.result.getUniqueUserId());
        assertEquals(selected.getUniqueTaskId(), presenter.result.getUniqueTaskId());
    }

    @Test
    void deletionDoesNotRecycleTheFactoryId() {
        interactor.execute(new DeleteTaskInputData(selected.getUniqueTaskId(), USER_ID));
        StudentTask next = task(factory, "New task");
        assertEquals(remaining.getUniqueTaskId() + 1, next.getUniqueTaskId());
    }

    @Test
    void rejectsMissingTaskWithoutChangingExistingTasks() {
        interactor.execute(new DeleteTaskInputData(999, USER_ID));
        assertFailure(presenter);
        assertUnchanged();
    }

    @Test
    void rejectsUnknownUserEvenIfTaskIdExistsForAnotherUser() {
        interactor.execute(new DeleteTaskInputData(selected.getUniqueTaskId(), 999));
        assertFailure(presenter);
        assertUnchanged();
    }

    @Test
    void reportsFailureForRepeatedDeletion() {
        interactor.execute(new DeleteTaskInputData(selected.getUniqueTaskId(), USER_ID));
        interactor.execute(new DeleteTaskInputData(selected.getUniqueTaskId(), USER_ID));

        assertEquals(1, presenter.successCalls);
        assertEquals(1, presenter.failureCalls);
        assertNull(presenter.result);
        assertEquals("Task could not be deleted.", presenter.error);
        assertTrue(dao.findById(USER_ID, selected.getUniqueTaskId()).isEmpty());
        assertSame(remaining, dao.findById(USER_ID, remaining.getUniqueTaskId()).orElseThrow());
    }

    @Test
    void reportsDaoFailureAndKeepsTheTask() {
        InMemoryTaskDataAccess rejectingDao = new InMemoryTaskDataAccess(List.of(selected)) {
            @Override
            public boolean delete(int userId, int taskId) {
                return false;
            }
        };
        new DeleteTaskInteractor(rejectingDao, presenter)
                .execute(new DeleteTaskInputData(selected.getUniqueTaskId(), USER_ID));

        assertFailure(presenter);
        assertSame(selected, rejectingDao.findById(USER_ID, selected.getUniqueTaskId()).orElseThrow());
    }

    private void assertUnchanged() {
        assertSame(selected, dao.findById(USER_ID, selected.getUniqueTaskId()).orElseThrow());
        assertSame(remaining, dao.findById(USER_ID, remaining.getUniqueTaskId()).orElseThrow());
        assertSame(otherUsersTask, dao.findById(OTHER_USER_ID, otherUsersTask.getUniqueTaskId()).orElseThrow());
    }

    private static void assertFailure(RecordingPresenter presenter) {
        assertEquals(0, presenter.successCalls);
        assertEquals(1, presenter.failureCalls);
        assertNull(presenter.result);
        assertEquals("Task could not be deleted.", presenter.error);
    }

    private static class RecordingPresenter implements DeleteTaskOutputBoundary {
        private DeleteTaskOutputData result;
        private String error;
        private int successCalls;
        private int failureCalls;

        @Override
        public void prepareSuccessView(DeleteTaskOutputData outputData) {
            successCalls++;
            result = outputData;
            error = null;
        }

        @Override
        public void prepareFailView(String message) {
            failureCalls++;
            result = null;
            error = message;
        }
    }
}
