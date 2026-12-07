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
class MonitoringFailureInteractorTest {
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
}
