package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.StorageFailure;
import usecase.holiday.*;
import usecase.monitoring.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;
class MonitoringHolidayAndAiInteractorTest {
    FakeUsers users; StudentTaskUser owner; FakeSession session; OutputRecorder output;
    Clock clock;
    LocalDate today; FakeHolidayLookup holidays; FakeAiCommentApi ai;
    @BeforeEach void setup() {
        today = LocalDate.now(); users = new FakeUsers(); session = new FakeSession(); output = new OutputRecorder(); holidays = new FakeHolidayLookup(); ai = new FakeAiCommentApi();
        clock = Clock.fixed(today.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        owner = new StudentUserFactory().createStudentUser("student", "", Country.CA); users.accounts.put(1, owner); session.setCurrentUserUniqueId(1);
    }
    MonitoringInteractor interactor() {
        return new MonitoringInteractor(users, session, new StudentTaskSortingStrategyFactory(), holidays, ai,
                new MonitoringPromptBuilder("Select {{selection}}, order {{ordering}}, {{today}}\n{{tasks}}"), clock, output);
    }
    void execute(MonitoringInteractor interactor, SortingStrategy selection, SortingStrategy ordering) {
        int previousSuccesses = output.successes;
        interactor.execute(new MonitoringInputData(selection, ordering, MonitoringInputData.Intent.OPEN));
        assertNull(output.error); assertNull(output.storage); assertNotNull(output.monitoring);
        assertEquals(previousSuccesses + 1, output.successes);
        assertEquals(0, output.failures);
        assertEquals(0, output.storageFailures);
        assertEquals(0, users.writes);
    }
    @Test void onlyOverdueResultsStillGenerateAi() {
        task(owner, today, "Overdue", 0, 1, 0, DifficultyLevel.EASY); MonitoringInteractor interactor = interactor();
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE); assertEquals(1, output.monitoring.rows.size());
        assertEquals(1, ai.calls);
        assertTrue(ai.prompt.contains("Title: Overdue;"));
    }
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void emptyAndFullyCompletedAccountsStillGenerateAi(boolean completed) {
        if (completed) {
            task(owner, today, "Completed overdue", 0, 1, 100, DifficultyLevel.EASY);
            task(owner, today, "Completed upcoming", 2, 1, 100, DifficultyLevel.EASY);
        }
        execute(interactor(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertTrue(output.monitoring.rows.isEmpty());
        assertTrue(holidays.requestedDates.isEmpty());
        assertEquals(1, ai.calls);
        assertTrue(ai.prompt.contains("No incomplete tasks"));
    }
    @Test void unavailableHolidayDataLeavesUnknownStatusAndStillCallsAiEveryTime() {
        StudentTask task = task(owner, today, "Task", 1, 1, 0, DifficultyLevel.EASY);
        holidays.unavailable = true;
        holidays.statuses.put(task.getDeadline(), HolidayStatus.UNKNOWN);
        MonitoringInteractor interactor = interactor();
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertTrue(output.monitoring.holidayDataUnavailable);
        assertEquals(HolidayStatus.UNKNOWN, output.monitoring.rows.get(0).holidayStatus);
        assertTrue(ai.prompt.contains("UNKNOWN"));
        assertEquals(2, ai.calls);
        assertEquals(2, holidays.calls);
        assertEquals(0, users.writes);
    }
    @Test void aiFailureHasExactMessageAndDoesNotSuppressTasks() {
        task(owner, today, "Task", 1, 1, 0, DifficultyLevel.EASY);
        holidays.statuses.put(today.plusDays(1), HolidayStatus.HOLIDAY);
        ai.fail = true;
        execute(interactor(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals("Error: Could not retrieve comments from AI.", output.monitoring.comment);
        assertEquals(1, output.monitoring.rows.size());
        assertEquals(HolidayStatus.HOLIDAY, output.monitoring.rows.get(0).holidayStatus);
        assertEquals(1, ai.calls);
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\n\t"})
    void blankOrNullAiResponseAlsoUsesExactErrorMessage(String response) {
        ai.response = response;
        execute(interactor(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals("Error: Could not retrieve comments from AI.", output.monitoring.comment);
        assertEquals(1, ai.calls);
    }
    @Test void holidayStatusesAndTaskFieldsAreIncludedInAiPromptAndOutputSnapshots() {
        StudentTask overdue = task(owner, today, "Overdue", 0, 10, 25, DifficultyLevel.DIFFICULT);
        StudentTask upcoming = task(owner, today, "Upcoming", 3, 2.5, 0, DifficultyLevel.EASY);
        holidays.statuses.put(overdue.getDeadline(), HolidayStatus.HOLIDAY);
        holidays.statuses.put(upcoming.getDeadline(), HolidayStatus.NOT_HOLIDAY);
        ai.response = "Advice";
        execute(interactor(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        MonitoringOutputData snapshot = output.monitoring;
        assertEquals(HolidayStatus.HOLIDAY, snapshot.rows.get(0).holidayStatus);
        assertEquals(HolidayStatus.NOT_HOLIDAY, snapshot.rows.get(1).holidayStatus);
        assertFalse(snapshot.holidayDataUnavailable);
        assertEquals(1, snapshot.rows.get(0).task.userId);
        assertEquals(overdue.getUniqueTaskId(), snapshot.rows.get(0).task.taskId);
        assertTrue(ai.prompt.contains("description: Overdue description"));
        assertTrue(ai.prompt.contains("completion: 25%"));
        assertTrue(ai.prompt.contains("difficulty: Difficult"));
        assertTrue(ai.prompt.contains("workload: OVERDUE; holiday: HOLIDAY"));
        assertTrue(ai.prompt.contains("workload: 1.3 hours/day; holiday: NOT_HOLIDAY"));

        overdue.setTitle("Changed");
        overdue.setCompletionProgress((byte) 100);
        owner.removeTask(upcoming);

        assertEquals("Overdue", snapshot.rows.get(0).task.title);
        assertEquals(25, snapshot.rows.get(0).task.progress);
        assertEquals(2, snapshot.rows.size());
        assertEquals("Advice", snapshot.comment);
    }
}
