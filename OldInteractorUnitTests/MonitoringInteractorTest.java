package use_case.monitoring;

import entity.DifficultyLevel;
import entity.StudentTask;
import entity.StudentTaskFactory;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MonitoringInteractorTest {
    private static final int USER_ID = 1;

    @Test
    void completedTaskIsNotDisplayed() {
        StudentTask completed = createTask(1, "Completed assignment", LocalDate.now().plusDays(1), (byte) 100);

        StudentTask incomplete = createTask(2, "Incomplete assignment", LocalDate.now().plusDays(2), (byte) 0);

        FakeDataAccess dataAccess = new FakeDataAccess(new ArrayList<StudentTask>(List.of(completed, incomplete)), "CA");

        CapturingPresenter presenter = new CapturingPresenter();

        MonitoringInteractor interactor = new MonitoringInteractor(dataAccess, noHolidays(), presenter);

        interactor.execute(new MonitoringInputData(USER_ID));

        MonitoringOutputData outputData = presenter.getLastSuccess();

        assertEquals(1, outputData.getTasks().size());
        assertEquals("Incomplete assignment", outputData.getTasks().get(0).getTitle());
    }

    @Test
    void taskDueTodayIsMarkedAsOverdue() {
        StudentTask dueToday = createTask(1, "Due today", LocalDate.now(), (byte) 20);

        CapturingPresenter presenter = new CapturingPresenter();

        MonitoringInteractor interactor = new MonitoringInteractor(
                new FakeDataAccess(
                        new ArrayList<StudentTask>(
                                List.of(dueToday)),
                        "CA"
                ),
                noHolidays(),
                presenter
        );

        interactor.execute(new MonitoringInputData(USER_ID));

        MonitoringOutputData.MonitoringTaskData task = presenter.getLastSuccess().getTasks().get(0);

        assertTrue(task.isOverdue());
    }

    @Test
    void overdueTasksAppearBeforeUpcomingTasksAndTitlesAreSorted() {
        LocalDate today = LocalDate.now();

        StudentTask oldOverdue = createTask(1, "Old overdue task", today.minusDays(2), (byte) 0);

        StudentTask recentOverdue = createTask(2, "Recent overdue task", today.minusDays(1), (byte) 0);

        StudentTask titleB = createTask(3, "Zebra task", today.plusDays(2), (byte) 0);

        StudentTask titleA = createTask(4, "Apple task", today.plusDays(2), (byte) 0);

        CapturingPresenter presenter = new CapturingPresenter();

        MonitoringInteractor interactor = new MonitoringInteractor(
                new FakeDataAccess(
                        new ArrayList<StudentTask>(
                                List.of(titleB, recentOverdue, titleA, oldOverdue)
                        ),
                        "CA"
                ),
                noHolidays(),
                presenter
        );

        interactor.execute(new MonitoringInputData(USER_ID));

        List<MonitoringOutputData.MonitoringTaskData> tasks = presenter.getLastSuccess().getTasks();

        assertEquals("Old overdue task", tasks.get(0).getTitle());
        assertEquals("Recent overdue task", tasks.get(1).getTitle());
        assertEquals("Apple task", tasks.get(2).getTitle());
        assertEquals("Zebra task", tasks.get(3).getTitle());
    }

    @Test
    void holidayServiceReceivesCountryCodeAndOutputContainsHoliday() {
        StudentTask task = createTask(1, "Canada Day task", LocalDate.of(2026, 7,
                1), (byte) 0);

        AtomicReference<String> receivedCountryCode = new AtomicReference<String>();

        HolidayService holidayService = (date, countryCode) -> {
            receivedCountryCode.set(countryCode);
            return Optional.of("Canada Day");
        };

        CapturingPresenter presenter = new CapturingPresenter();

        MonitoringInteractor interactor = new MonitoringInteractor(
                new FakeDataAccess(
                        new ArrayList<StudentTask>(List.of(task)),
                        "CA"
                ),
                holidayService,
                presenter
        );

        interactor.execute(new MonitoringInputData(USER_ID));

        MonitoringOutputData.MonitoringTaskData outputTask = presenter.getLastSuccess().getTasks().get(0);

        assertEquals("CA", receivedCountryCode.get());
        assertEquals(Optional.of("Canada Day"), outputTask.getHolidayName());
    }

    @Test
    void emptyTaskListShowsSuccessWithEmptyResult() {
        CapturingPresenter presenter = new CapturingPresenter();

        MonitoringInteractor interactor = new MonitoringInteractor(
                new FakeDataAccess(
                        new ArrayList<StudentTask>(),
                        "CA"
                ),
                noHolidays(),
                presenter
        );

        interactor.execute(new MonitoringInputData(USER_ID));

        assertTrue(presenter.getLastSuccess().getTasks().isEmpty());
        assertEquals(null, presenter.getFailureMessage());
    }

    @Test
    void rerunningAfterTaskEditOrDeletionReturnsUpdatedTasks() {
        StudentTask task = createTask(1, "Original title", LocalDate.now().plusDays(1), (byte) 0);

        List<StudentTask> tasks = new ArrayList<StudentTask>(List.of(task));

        FakeDataAccess dataAccess = new FakeDataAccess(tasks, "CA");
        CapturingPresenter presenter = new CapturingPresenter();

        MonitoringInteractor interactor = new MonitoringInteractor(dataAccess, noHolidays(), presenter);

        interactor.execute(new MonitoringInputData(USER_ID));

        task.setTitle("Updated title");

        interactor.execute(new MonitoringInputData(USER_ID));

        assertEquals("Updated title", presenter.getLastSuccess().getTasks().get(0).getTitle());

        tasks.remove(task);

        interactor.execute(new MonitoringInputData(USER_ID));

        assertTrue(presenter.getLastSuccess().getTasks().isEmpty());
    }

    @Test
    void missingCountryCodeTriggersFailureCallback() {
        StudentTask task = createTask(1, "Task without country", LocalDate.now().plusDays(1), (byte) 0);

        CapturingPresenter presenter = new CapturingPresenter();

        MonitoringInteractor interactor = new MonitoringInteractor(
                new FakeDataAccess(
                        new ArrayList<StudentTask>(List.of(task)),
                        ""
                ),
                noHolidays(),
                presenter
        );

        interactor.execute(new MonitoringInputData(USER_ID));

        assertEquals("Country code not found.", presenter.getFailureMessage());

        assertFalse(presenter.hasSuccess());
    }

    private StudentTask createTask(int firstTaskId, String title, LocalDate deadline, byte completionProgress) {
        StudentTaskFactory taskFactory = new StudentTaskFactory(firstTaskId, USER_ID);

        return taskFactory.createStudentTask(title, "", deadline, 10.0,
                completionProgress, DifficultyLevel.AVERAGE);
    }

    private HolidayService noHolidays() {
        return (date, countryCode) -> Optional.empty();
    }

    private static class FakeDataAccess implements MonitoringDataAccessInterface {

        private final List<StudentTask> tasks;
        private final String countryCode;

        FakeDataAccess(List<StudentTask> tasks, String countryCode) {
            this.tasks = tasks;
            this.countryCode = countryCode;
        }

        @Override
        public List<StudentTask> getTasksByUserId(int uniqueUserId) {
            return tasks;
        }

        @Override
        public String getCountryCodeByUserId(int uniqueUserId) {
            return countryCode;
        }
    }

    private static class CapturingPresenter implements MonitoringOutputBoundary {

        private final List<MonitoringOutputData> successfulOutputs = new ArrayList<MonitoringOutputData>();

        private String failureMessage;

        @Override
        public void prepareSuccessView(
                MonitoringOutputData outputData
        ) {
            successfulOutputs.add(outputData);
        }

        @Override
        public void prepareFailView(String errorMessage) {
            failureMessage = errorMessage;
        }

        MonitoringOutputData getLastSuccess() {
            return successfulOutputs.get(successfulOutputs.size() - 1);
        }

        String getFailureMessage() {
            return failureMessage;
        }

        boolean hasSuccess() {
            return !successfulOutputs.isEmpty();
        }
    }
}