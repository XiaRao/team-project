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
class MonitoringInteractorTest {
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
    @ParameterizedTest @CsvSource({
        "BY_DUE_DATE, BY_DUE_DATE, A B C",
        "BY_DUE_DATE, BY_DIFFICULTY_LEVEL, C B A",
        "BY_DUE_DATE, BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, A B C",
        "BY_DIFFICULTY_LEVEL, BY_DUE_DATE, B C D",
        "BY_DIFFICULTY_LEVEL, BY_DIFFICULTY_LEVEL, C D B",
        "BY_DIFFICULTY_LEVEL, BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, B C D",
        "BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, BY_DUE_DATE, A B E",
        "BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, BY_DIFFICULTY_LEVEL, B A E",
        "BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, A E B"})
    void selectionAndOrderingAreIndependentAndAlwaysFollowAllOverdueRows(SortingStrategy selection, SortingStrategy ordering, String expected) {
        sample(owner, today); execute(interactor(), selection, ordering);
        List<String> titles = output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList());
        assertEquals(List.of("Overdue earlier", "Overdue later"), titles.subList(0,2));
        assertEquals(Arrays.asList(expected.split(" ")), titles.subList(2,5)); assertEquals(1, ai.calls);
        assertEquals(Country.CA, holidays.requestedCountry);
        assertEquals(5, holidays.requestedDates.size()); assertEquals(today.minusDays(1), holidays.requestedDates.get(0));
        int previous = -1;
        for (String title : titles) { int index = ai.prompt.indexOf("Title: " + title + ";"); assertTrue(index > previous); previous = index; }
        assertFalse(ai.prompt.contains("Completed")); assertEquals(9, owner.getTasks().size());
        assertEquals(selection, output.monitoring.selection);
        assertEquals(ordering, output.monitoring.ordering);
        assertEquals(MonitoringInputData.Intent.OPEN, output.monitoring.intent);
        assertEquals("Comment", output.monitoring.comment);
        assertTrue(ai.prompt.contains(selection.getDisplayName()));
        assertTrue(ai.prompt.contains(ordering.getDisplayName()));
        assertTrue(ai.prompt.contains(today.toString()));
    }
    @ParameterizedTest @EnumSource(SortingStrategy.class)
    void workloadLabelsAndOneDecimalRoundingApplyInEveryMode(SortingStrategy strategy) {
        task(owner, today, "Overdue", 0, 10, 0, DifficultyLevel.EASY); task(owner, today, "Urgent", 1, 10, 0, DifficultyLevel.EASY);
        task(owner, today, "Half up", 3, 2.5, 0, DifficultyLevel.EASY); task(owner, today, "Trailing zero", 4, 12, 50, DifficultyLevel.EASY);
        execute(interactor(), strategy, strategy);
        Map<String, MonitoringTaskData> rows = output.monitoring.rows.stream()
                .collect(Collectors.toMap(row -> row.task.title, row -> row));
        assertEquals(MonitoringTaskData.WorkloadKind.OVERDUE, rows.get("Overdue").workloadKind);
        assertEquals(MonitoringTaskData.WorkloadKind.URGENT, rows.get("Urgent").workloadKind);
        assertNull(rows.get("Overdue").suggestedHours);
        assertNull(rows.get("Urgent").suggestedHours);
        assertEquals("1.3", rows.get("Half up").suggestedHours.toPlainString());
        assertEquals("2.0", rows.get("Trailing zero").suggestedHours.toPlainString());
    }
    @Test void rankingUsesExactValuesEvenWhenDisplayedValuesMatch() {
        task(owner, today, "A lower", 2, 1.21, 0, DifficultyLevel.EASY); task(owner, today, "Z higher", 2, 1.24, 0, DifficultyLevel.EASY);
        execute(interactor(), SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);
        assertEquals("Z higher", output.monitoring.rows.get(0).task.title);
        assertEquals("1.2", output.monitoring.rows.get(0).suggestedHours.toPlainString());
        assertEquals("1.2", output.monitoring.rows.get(1).suggestedHours.toPlainString());
    }
    @ParameterizedTest @EnumSource(SortingStrategy.class)
    void caseInsensitiveTitlesBreakBothSelectionAndOrderingTies(SortingStrategy strategy) {
        for (String title : List.of("Zebra", "beta", "Alpha", "gamma")) task(owner, today, title, 3, 1, 0, DifficultyLevel.AVERAGE);
        execute(interactor(), strategy, strategy);
        assertEquals(List.of("Alpha", "beta", "gamma"), output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList()));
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
    @Test void repeatedExecutionRetrievesLatestDataAndRetainsNoExecutionInput() {
        StudentTask task = task(owner, today, "Task", 2, 1, 0, DifficultyLevel.EASY); MonitoringInteractor interactor = interactor();
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        task.setCompletionProgress((byte) 100);
        interactor.execute(new MonitoringInputData(SortingStrategy.BY_DIFFICULTY_LEVEL, SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.UPDATE));
        assertTrue(output.monitoring.rows.isEmpty()); assertEquals(MonitoringInputData.Intent.UPDATE, output.monitoring.intent); assertEquals(2, users.reads);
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
    @Test void accountReadFailureAbortsBeforeHolidayAndAi() {
        users.failRead = true;
        interactor().execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN));
        assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.successes);
        assertEquals(0, output.failures);
        assertEquals(0, holidays.calls);
        assertEquals(0, ai.calls);
        assertEquals(0, users.writes);
    }
    @Test void holidayWriteFailureAbortsPublicationAndAi() {
        task(owner, today, "Task", 1, 1, 0, DifficultyLevel.EASY);
        holidays.failure = StorageFailure.Operation.WRITE;
        interactor().execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.successes);
        assertEquals(0, output.failures);
        assertEquals(1, holidays.calls);
        assertEquals(0, ai.calls);
        assertEquals(0, users.writes);
    }
    @Test void holidayReadFailureAbortsPublicationAndAi() {
        task(owner, today, "Task", 1, 1, 0, DifficultyLevel.EASY);
        holidays.failure = StorageFailure.Operation.READ;
        interactor().execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN));
        assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.successes);
        assertEquals(0, output.failures);
        assertEquals(1, holidays.calls);
        assertEquals(0, ai.calls);
        assertEquals(0, users.writes);
    }
    @Test void monitoringReadsTheCurrentAccountThroughItsOwnPortOnEveryExecution() {
        task(owner, today, "First account", 2, 1, 0, DifficultyLevel.EASY);
        StudentTaskUser second = new StudentUserFactory(2).createStudentUser("other", "", Country.US);
        task(second, today, "Second account", 2, 1, 0, DifficultyLevel.EASY);
        users.accounts.put(2, second);
        MonitoringInteractor monitor = interactor();
        execute(monitor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals("First account", output.monitoring.rows.get(0).task.title);
        assertEquals(Country.CA, holidays.requestedCountry);
        session.setCurrentUserUniqueId(2);
        execute(monitor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals("Second account", output.monitoring.rows.get(0).task.title);
        assertEquals(2, output.monitoring.rows.get(0).task.userId);
        assertEquals(Country.US, holidays.requestedCountry);
        assertEquals(List.of(1, 2), users.loadedUserIds);
        assertEquals(2, holidays.calls);
        assertEquals(2, ai.calls);
        assertEquals(2, output.successes);
        assertEquals(0, output.failures);
        assertEquals(0, output.storageFailures);
    }
    @Test void monitoringWithoutSessionDoesNotReadOrCallHolidayOrAi() {
        session.clearUser();

        interactor().execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN));

        assertEquals("Please log in first.", output.error.message());
        assertEquals(1, output.failures);
        assertEquals(0, output.successes);
        assertEquals(0, output.storageFailures);
        assertNull(output.monitoring);
        assertTrue(users.loadedUserIds.isEmpty());
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertEquals(0, holidays.calls);
        assertEquals(0, ai.calls);
    }
    @Test void everyOverdueTaskIsIncludedAndSortedIndependentlyOfUpcomingStrategies() {
        task(owner, today, "zebra", 0, 1, 0, DifficultyLevel.DIFFICULT);
        task(owner, today, "beta", -1, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "Alpha", -1, 1, 0, DifficultyLevel.DIFFICULT);
        task(owner, today, "Oldest", -2, 1, 0, DifficultyLevel.AVERAGE);
        task(owner, today, "First upcoming", 2, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "Second upcoming", 3, 2, 0, DifficultyLevel.AVERAGE);

        execute(interactor(), SortingStrategy.BY_DIFFICULTY_LEVEL,
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);

        assertEquals(List.of("Oldest", "Alpha", "beta", "zebra", "First upcoming", "Second upcoming"),
                output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList()));
        assertEquals(6, holidays.requestedDates.size());
        assertEquals(6, owner.getTasks().size());
        assertEquals(0, users.writes);
    }

    @Test void equalWorkloadsUseDeadlineBeforeTitleAndTomorrowTiesUseTitle() {
        task(owner, today, "z tomorrow", 1, 1, 99, DifficultyLevel.EASY);
        task(owner, today, "Alpha tomorrow", 1, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "z earlier", 2, 4, 50, DifficultyLevel.EASY);
        task(owner, today, "Alpha later", 3, 4, 0, DifficultyLevel.EASY);

        execute(interactor(), SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY,
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);

        assertEquals(List.of("Alpha tomorrow", "z tomorrow", "z earlier"),
                output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList()));
        assertEquals("2.0", output.monitoring.rows.get(2).suggestedHours.toPlainString());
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
    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void holidayStorageFailurePreservesPreviousOutputAndAbortsBeforeAi(StorageFailure.Operation operation) {
        StudentTask original = task(owner, today, "Task", 2, 1, 0, DifficultyLevel.EASY);
        MonitoringInteractor monitor = interactor();
        execute(monitor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        MonitoringOutputData previous = output.monitoring;
        holidays.failure = operation;

        monitor.execute(new MonitoringInputData(SortingStrategy.BY_DIFFICULTY_LEVEL,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.UPDATE));

        assertSame(previous, output.monitoring);
        assertEquals(operation, output.storage.operation);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.failures);
        assertEquals(1, output.successes);
        assertEquals(1, ai.calls);
        assertEquals(2, holidays.calls);
        assertSame(original, owner.getTask(original.getUniqueTaskId()));
        assertEquals(0, users.writes);
    }
    @Test void reopeningReflectsDeletionsNewTasksAndReopenedCompletedTasks() {
        StudentTask removed = task(owner, today, "Removed", 2, 1, 0, DifficultyLevel.EASY);
        StudentTask reopened = task(owner, today, "Reopened", 3, 1, 100, DifficultyLevel.EASY);
        MonitoringInteractor monitor = interactor();
        execute(monitor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals(List.of("Removed"), output.monitoring.rows.stream()
                .map(row -> row.task.title).collect(Collectors.toList()));

        owner.removeTask(removed);
        reopened.setCompletionProgress((byte) 50);
        task(owner, today, "New", 4, 1, 0, DifficultyLevel.EASY);
        execute(monitor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);

        assertEquals(List.of("Reopened", "New"), output.monitoring.rows.stream()
                .map(row -> row.task.title).collect(Collectors.toList()));
        assertEquals(2, users.reads);
        assertEquals(2, ai.calls);
    }

    @Test void classificationAndDisplayCalculationsUseTheInjectedClock() {
        // Due-date mode avoids the workload comparator's explicitly deferred independent date.
        today = LocalDate.of(2000, 1, 1);
        clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        task(owner, today, "Today", 0, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "Tomorrow", 1, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "Later", 3, 5, 0, DifficultyLevel.EASY);

        execute(interactor(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);

        assertEquals(MonitoringTaskData.WorkloadKind.OVERDUE, output.monitoring.rows.get(0).workloadKind);
        assertEquals(MonitoringTaskData.WorkloadKind.URGENT, output.monitoring.rows.get(1).workloadKind);
        assertEquals("2.5", output.monitoring.rows.get(2).suggestedHours.toPlainString());
        assertTrue(ai.prompt.contains("2000-01-01"));
    }
}
