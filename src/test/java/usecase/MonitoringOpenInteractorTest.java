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
class MonitoringOpenInteractorTest {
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
        assertEquals(MonitoringInputData.Intent.OPEN, output.monitoring.intent);
        assertEquals(SortingStrategy.BY_DUE_DATE, output.monitoring.selection);
        assertEquals(SortingStrategy.BY_DUE_DATE, output.monitoring.ordering);
        assertEquals(0, output.failures);
        assertEquals(0, output.storageFailures);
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
}
