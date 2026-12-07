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
class MonitoringStrategyChangeInteractorTest {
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
    void execute(MonitoringInteractor interactor, SortingStrategy selection, SortingStrategy ordering, MonitoringInputData.Intent intent) {
        int previousSuccesses = output.successes;
        interactor.execute(new MonitoringInputData(selection, ordering, intent));
        assertNull(output.error); assertNull(output.storage); assertNotNull(output.monitoring);
        assertEquals(previousSuccesses + 1, output.successes);
        assertEquals(intent, output.monitoring.intent);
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
        sample(owner, today); execute(interactor(), selection, ordering, MonitoringInputData.Intent.UPDATE);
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
        assertEquals(MonitoringInputData.Intent.UPDATE, output.monitoring.intent);
        assertEquals("Comment", output.monitoring.comment);
        assertTrue(ai.prompt.contains(selection.getDisplayName()));
        assertTrue(ai.prompt.contains(ordering.getDisplayName()));
        assertTrue(ai.prompt.contains(today.toString()));
    }
    @Test void rankingUsesExactValuesEvenWhenDisplayedValuesMatch() {
        task(owner, today, "A lower", 2, 1.21, 0, DifficultyLevel.EASY); task(owner, today, "Z higher", 2, 1.24, 0, DifficultyLevel.EASY);
        execute(interactor(), SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, MonitoringInputData.Intent.UPDATE);
        assertEquals("Z higher", output.monitoring.rows.get(0).task.title);
        assertEquals("1.2", output.monitoring.rows.get(0).suggestedHours.toPlainString());
        assertEquals("1.2", output.monitoring.rows.get(1).suggestedHours.toPlainString());
    }
    @ParameterizedTest @EnumSource(SortingStrategy.class)
    void caseInsensitiveTitlesBreakBothSelectionAndOrderingTies(SortingStrategy strategy) {
        for (String title : List.of("Zebra", "beta", "Alpha", "gamma")) task(owner, today, title, 3, 1, 0, DifficultyLevel.AVERAGE);
        execute(interactor(), strategy, strategy, MonitoringInputData.Intent.UPDATE);
        assertEquals(List.of("Alpha", "beta", "gamma"), output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList()));
    }
    @Test void repeatedExecutionRetrievesLatestDataAndRetainsNoExecutionInput() {
        StudentTask task = task(owner, today, "Task", 2, 1, 0, DifficultyLevel.EASY); MonitoringInteractor interactor = interactor();
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        task.setCompletionProgress((byte) 100);
        interactor.execute(new MonitoringInputData(SortingStrategy.BY_DIFFICULTY_LEVEL, SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.UPDATE));
        assertTrue(output.monitoring.rows.isEmpty()); assertEquals(MonitoringInputData.Intent.UPDATE, output.monitoring.intent); assertEquals(2, users.reads);
    }
    @Test void everyOverdueTaskIsIncludedAndSortedIndependentlyOfUpcomingStrategies() {
        task(owner, today, "zebra", 0, 1, 0, DifficultyLevel.DIFFICULT);
        task(owner, today, "beta", -1, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "Alpha", -1, 1, 0, DifficultyLevel.DIFFICULT);
        task(owner, today, "Oldest", -2, 1, 0, DifficultyLevel.AVERAGE);
        task(owner, today, "First upcoming", 2, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "Second upcoming", 3, 2, 0, DifficultyLevel.AVERAGE);

        execute(interactor(), SortingStrategy.BY_DIFFICULTY_LEVEL,
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, MonitoringInputData.Intent.UPDATE);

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
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, MonitoringInputData.Intent.UPDATE);

        assertEquals(List.of("Alpha tomorrow", "z tomorrow", "z earlier"),
                output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList()));
        assertEquals("2.0", output.monitoring.rows.get(2).suggestedHours.toPlainString());
    }
}
