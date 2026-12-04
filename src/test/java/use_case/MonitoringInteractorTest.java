package use_case;
import entity.*;
import interface_adapter.session.SessionManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import support.*;
import use_case.common.StorageFailure;
import use_case.common.ApiFailure;
import use_case.holiday.*;
import use_case.monitoring.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;
class MonitoringInteractorTest {
    FakeUsers users; StudentTaskUser owner; SessionManager session; OutputRecorder output;
    LocalDate today; List<LocalDate> requestedDates; String prompt; AtomicInteger aiCalls;
    @BeforeEach void setup() {
        today = LocalDate.now(); users = new FakeUsers(); session = new SessionManager(); output = new OutputRecorder(); aiCalls = new AtomicInteger();
        owner = new StudentUserFactory().createStudentUser("student", "", Country.CA); users.accounts.put(1, owner); session.setCurrentUserUniqueId(1);
    }
    StudentTask task(String title, int days, double hours, int progress, DifficultyLevel difficulty) {
        StudentTask task = owner.studentTaskFactory.createStudentTask(title, title + " description", today.plusDays(days), hours, (byte) progress, difficulty);
        owner.addTask(task); return task;
    }
    MonitoringInteractor interactor(HolidayLookupBoundary holidays, AiCommentApiBoundary ai) {
        return new MonitoringInteractor(users, session, new StudentTaskSortingStrategyFactory(), holidays, ai,
                new MonitoringPromptBuilder("Select {{selection}}, order {{ordering}}, {{today}}\n{{tasks}}"), Clock.systemDefaultZone(), output);
    }
    MonitoringInteractor interactor() {
        return interactor((country, dates) -> {
            assertEquals(Country.CA, country); requestedDates = new ArrayList<>(dates);
            Map<LocalDate, HolidayStatus> statuses = new HashMap<>(); dates.forEach(date -> statuses.put(date, HolidayStatus.NOT_HOLIDAY));
            return new HolidayLookupResult(statuses, false);
        }, text -> { aiCalls.incrementAndGet(); prompt = text; return "Comment"; });
    }
    void execute(MonitoringInteractor interactor, SortingStrategy selection, SortingStrategy ordering) {
        interactor.execute(new MonitoringInputData(selection, ordering, MonitoringInputData.Intent.OPEN));
        assertNull(output.error); assertNull(output.storage); assertNotNull(output.monitoring);
    }
    void sample() {
        task("Overdue later", 0, 1, 0, DifficultyLevel.EASY);
        task("Overdue earlier", -1, 99, 0, DifficultyLevel.DIFFICULT);
        task("Completed overdue", -2, 1, 100, DifficultyLevel.EASY);
        task("A", 1, 1, 0, DifficultyLevel.EASY);
        task("B", 2, 8, 0, DifficultyLevel.AVERAGE);
        task("C", 3, 12, 0, DifficultyLevel.DIFFICULT);
        task("D", 4, 3, 0, DifficultyLevel.DIFFICULT);
        task("E", 5, 40, 0, DifficultyLevel.EASY);
        task("Completed upcoming", 1, 100, 100, DifficultyLevel.DIFFICULT);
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
        sample(); execute(interactor(), selection, ordering);
        List<String> titles = output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList());
        assertEquals(List.of("Overdue earlier", "Overdue later"), titles.subList(0,2));
        assertEquals(Arrays.asList(expected.split(" ")), titles.subList(2,5)); assertEquals(1, aiCalls.get());
        assertEquals(5, requestedDates.size()); assertEquals(today.minusDays(1), requestedDates.get(0));
        int previous = -1;
        for (String title : titles) { int index = prompt.indexOf("Title: " + title + ";"); assertTrue(index > previous); previous = index; }
        assertFalse(prompt.contains("Completed")); assertEquals(9, owner.getTasks().size());
    }
    @Test void workloadLabelsAndOneDecimalRoundingApplyInEveryMode() {
        task("Overdue", 0, 10, 0, DifficultyLevel.EASY); task("Urgent", 1, 10, 0, DifficultyLevel.EASY);
        task("Half up", 3, 2.5, 0, DifficultyLevel.EASY); task("Trailing zero", 4, 12, 50, DifficultyLevel.EASY);
        execute(interactor(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals(MonitoringTaskData.WorkloadKind.OVERDUE, output.monitoring.rows.get(0).workloadKind);
        assertEquals(MonitoringTaskData.WorkloadKind.URGENT, output.monitoring.rows.get(1).workloadKind);
        assertEquals("1.3", output.monitoring.rows.get(2).suggestedHours.toPlainString());
        assertEquals("2.0", output.monitoring.rows.get(3).suggestedHours.toPlainString());
    }
    @Test void rankingUsesExactValuesEvenWhenDisplayedValuesMatch() {
        task("A lower", 2, 1.21, 0, DifficultyLevel.EASY); task("Z higher", 2, 1.24, 0, DifficultyLevel.EASY);
        execute(interactor(), SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);
        assertEquals("Z higher", output.monitoring.rows.get(0).task.title);
        assertEquals("1.2", output.monitoring.rows.get(0).suggestedHours.toPlainString());
        assertEquals("1.2", output.monitoring.rows.get(1).suggestedHours.toPlainString());
    }
    @Test void caseInsensitiveTitlesBreakBothSelectionAndOrderingTies() {
        for (String title : List.of("Zebra", "beta", "Alpha", "gamma")) task(title, 3, 1, 0, DifficultyLevel.AVERAGE);
        execute(interactor(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DIFFICULTY_LEVEL);
        assertEquals(List.of("Alpha", "beta", "gamma"), output.monitoring.rows.stream().map(row -> row.task.title).collect(Collectors.toList()));
    }
    @Test void onlyOverdueAndEmptyResultsStillGenerateAi() {
        task("Overdue", 0, 1, 0, DifficultyLevel.EASY); MonitoringInteractor interactor = interactor();
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE); assertEquals(1, output.monitoring.rows.size());
        owner.getTask(1).setCompletionProgress((byte)100); execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertTrue(output.monitoring.rows.isEmpty()); assertTrue(requestedDates.isEmpty()); assertEquals(2, aiCalls.get()); assertTrue(prompt.contains("No incomplete tasks"));
    }
    @Test void repeatedExecutionRetrievesLatestDataAndRetainsNoExecutionInput() {
        StudentTask task = task("Task", 2, 1, 0, DifficultyLevel.EASY); MonitoringInteractor interactor = interactor();
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        task.setCompletionProgress((byte) 100);
        interactor.execute(new MonitoringInputData(SortingStrategy.BY_DIFFICULTY_LEVEL, SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.UPDATE));
        assertTrue(output.monitoring.rows.isEmpty()); assertEquals(MonitoringInputData.Intent.UPDATE, output.monitoring.intent); assertEquals(2, users.reads);
    }
    @Test void holidayApiFailureLeavesUnknownStatusAndStillCallsAiEveryTime() {
        task("Task", 1, 1, 0, DifficultyLevel.EASY); FakeHolidayCache cache = new FakeHolidayCache();
        HolidayLookupService service = new HolidayLookupService(cache, (country, year) -> { throw new ApiFailure("unavailable"); });
        MonitoringInteractor interactor = interactor(service, text -> { aiCalls.incrementAndGet(); assertTrue(text.contains("UNKNOWN")); return "OK"; });
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertTrue(output.monitoring.holidayDataUnavailable); assertEquals(HolidayStatus.UNKNOWN, output.monitoring.rows.get(0).holidayStatus);
        assertEquals(2, aiCalls.get()); assertTrue(cache.entries.isEmpty());
    }
    @Test void aiFailureHasExactMessageAndDoesNotSuppressTasks() {
        task("Task", 1, 1, 0, DifficultyLevel.EASY);
        MonitoringInteractor interactor = interactor((country, dates) -> new HolidayLookupResult(Map.of(today.plusDays(1), HolidayStatus.HOLIDAY), false),
                text -> { throw new ApiFailure("failure"); });
        execute(interactor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals("Error: Could not retrieve comments from AI.", output.monitoring.comment); assertEquals(1, output.monitoring.rows.size());
    }
    @Test void blankAiResponseAlsoUsesExactErrorMessage() {
        execute(interactor((country, dates) -> new HolidayLookupResult(Map.of(), false), text -> " "), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals(MonitoringInteractor.AI_ERROR, output.monitoring.comment);
    }
    @Test void accountReadFailureAbortsBeforeHolidayAndAi() {
        users.failRead = true;
        interactor((country, dates) -> { fail("Holiday lookup must not run"); return null; }, text -> { fail("AI must not run"); return null; })
                .execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN));
        assertEquals(StorageFailure.Operation.READ, output.storage.operation); assertEquals(0, output.successes);
    }
    @Test void holidayCacheWriteFailureAbortsPublicationAndAi() {
        task("Task", 1, 1, 0, DifficultyLevel.EASY); FakeHolidayCache cache = new FakeHolidayCache(); cache.failWrite = true;
        interactor(new HolidayLookupService(cache, (country, year) -> Set.of()), text -> { fail("AI must not run"); return null; })
                .execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertEquals(0, output.successes); assertTrue(cache.entries.isEmpty());
    }
    @Test void holidayCacheReadFailureAbortsPublicationAndAi() {
        task("Task", 1, 1, 0, DifficultyLevel.EASY);
        FakeHolidayCache cache = new FakeHolidayCache();
        cache.failRead = true;
        HolidayLookupService service = new HolidayLookupService(cache, (country, year) -> {
            fail("The holiday API must not run after a cache read failure");
            return Set.of();
        });
        interactor(service, text -> {
            fail("AI must not run after a cache read failure");
            return null;
        }).execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN));
        assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        assertEquals(0, output.successes);
        assertEquals(0, cache.writes);
    }

    @Test void monitoringReadsTheCurrentAccountThroughItsOwnPortOnEveryExecution() {
        task("First account", 2, 1, 0, DifficultyLevel.EASY);
        StudentTaskUser second = new StudentUserFactory(2).createStudentUser("other", "", Country.US);
        second.addTask(second.studentTaskFactory.createStudentTask("Second account", "", today.plusDays(2)));
        users.accounts.put(2, second);
        List<Integer> requestedUsers = new ArrayList<>();
        List<Country> requestedCountries = new ArrayList<>();
        MonitoringDataAccessInterface data = userId -> {
            requestedUsers.add(userId);
            StudentTaskUser account = users.accounts.get(userId);
            return new MonitoringData(account.getCountryCode(), account.getTasks());
        };
        MonitoringInteractor monitor = new MonitoringInteractor(data, session,
                new StudentTaskSortingStrategyFactory(), (country, dates) -> {
                    requestedCountries.add(country);
                    return new HolidayLookupResult(Map.of(today.plusDays(2), HolidayStatus.NOT_HOLIDAY), false);
                }, text -> "Comment", new MonitoringPromptBuilder("{{tasks}}"),
                Clock.systemDefaultZone(), output);
        execute(monitor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals("First account", output.monitoring.rows.get(0).task.title);
        session.setCurrentUserUniqueId(2);
        execute(monitor, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE);
        assertEquals("Second account", output.monitoring.rows.get(0).task.title);
        assertEquals(2, output.monitoring.rows.get(0).task.userId);
        assertEquals(List.of(1, 2), requestedUsers);
        assertEquals(List.of(Country.CA, Country.US), requestedCountries);
        session.clearUser();
        // Reuse the same interactor: a logged-out execution must not read an old account.
        monitor.execute(new MonitoringInputData(SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.UPDATE));
        assertEquals(List.of(1, 2), requestedUsers);
        assertEquals(List.of(Country.CA, Country.US), requestedCountries);
        assertEquals(2, output.successes);
        assertEquals("Please log in first.", output.error.message());
    }
}
