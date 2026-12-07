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
class MonitoringWorkloadInteractorTest {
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
