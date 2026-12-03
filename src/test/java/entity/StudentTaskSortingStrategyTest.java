package entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class StudentTaskSortingStrategyTest {
    private LocalDate today;
    private final StudentTaskSortingStrategyFactory factory = new StudentTaskSortingStrategyFactory();

    @BeforeEach
    void captureReferenceDate() {
        today = LocalDate.now();
    }

    @ParameterizedTest
    @MethodSource("strategyOrders")
    void factoryCreatesEachRequestedOrdering(SortingStrategy strategy, List<Integer> expectedIds) {
        StudentTask soonEasy = task(1, "Soon", 2, 2, 0, DifficultyLevel.EASY);
        StudentTask middleAverage = task(2, "Middle", 3, 100, 99, DifficultyLevel.AVERAGE);
        StudentTask laterDifficult = task(3, "Later", 4, 60, 0, DifficultyLevel.DIFFICULT);
        List<StudentTask> tasks = new ArrayList<>(List.of(middleAverage, laterDifficult, soonEasy));
        tasks.sort(strategy(strategy));
        assertEquals(expectedIds, tasks.stream().map(StudentTask::getUniqueTaskId).collect(Collectors.toList()));
    }

    static Stream<Arguments> strategyOrders() {
        return Stream.of(
                Arguments.of(SortingStrategy.BY_DUE_DATE, List.of(1, 2, 3)),
                Arguments.of(SortingStrategy.BY_DIFFICULTY_LEVEL, List.of(3, 2, 1)),
                Arguments.of(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, List.of(3, 1, 2)));
    }

    @Test
    void dueDateOrderingUsesEarlierDeadlineBeforeTitle() {
        StudentTask earlier = task(1, "Zulu", 2, 1, 0, DifficultyLevel.EASY);
        StudentTask later = task(2, "Alpha", 3, 1, 0, DifficultyLevel.EASY);
        assertTrue(strategy(SortingStrategy.BY_DUE_DATE).compare(earlier, later) < 0);
    }

    @Test
    void dueDateTiesUseCaseInsensitiveTitleAndEqualKeysCompareEqually() {
        Comparator<StudentTask> comparator = strategy(SortingStrategy.BY_DUE_DATE);
        StudentTask alpha = task(1, "alpha", 3, 1, 0, DifficultyLevel.EASY);
        StudentTask beta = task(2, "Beta", 3, 1, 0, DifficultyLevel.EASY);
        StudentTask upperAlpha = task(3, "ALPHA", 3, 1, 0, DifficultyLevel.EASY);
        assertTrue(comparator.compare(alpha, beta) < 0);
        assertEquals(0, comparator.compare(alpha, upperAlpha));
    }

    @Test
    void difficultyTiesUseEarlierDeadlineThenCaseInsensitiveTitle() {
        StudentTask later = task(1, "Aardvark", 5, 1, 0, DifficultyLevel.DIFFICULT);
        StudentTask beta = task(2, "Beta", 3, 1, 0, DifficultyLevel.DIFFICULT);
        StudentTask alpha = task(3, "alpha", 3, 1, 0, DifficultyLevel.DIFFICULT);
        List<StudentTask> tasks = new ArrayList<>(List.of(later, beta, alpha));
        tasks.sort(strategy(SortingStrategy.BY_DIFFICULTY_LEVEL));
        assertEquals(List.of(alpha, beta, later), tasks);
    }

    @Test
    void workloadTiesUseEarlierDeadlineThenTitleEvenForRecurringQuotients() {
        StudentTask later = task(1, "Aardvark", 7, 2, 0, DifficultyLevel.AVERAGE);
        StudentTask beta = task(2, "Beta", 4, 1, 0, DifficultyLevel.AVERAGE);
        StudentTask alpha = task(3, "alpha", 4, 1, 0, DifficultyLevel.AVERAGE);
        List<StudentTask> tasks = new ArrayList<>(List.of(later, beta, alpha));
        tasks.sort(strategy(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY));
        assertEquals(List.of(alpha, beta, later), tasks);
    }

    @Test
    void workloadPriorityUsesExactValuesBeforeTitleWhenRoundedDisplaysMatch() {
        StudentTask smaller = task(1, "Alpha", 2, 1.000001, 0, DifficultyLevel.EASY);
        StudentTask larger = task(2, "Zulu", 2, 1.000002, 0, DifficultyLevel.EASY);
        assertTrue(strategy(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY).compare(larger, smaller) < 0);
    }

    @Test
    void tomorrowTasksOutrankFiniteValuesAndUseTitleTiebreakerBetweenInfinities() {
        StudentTask finite = task(1, "Aardvark", 2, Double.MAX_VALUE, 0, DifficultyLevel.EASY);
        StudentTask tomorrowZulu = task(2, "Zulu", 1, 0.5, 99, DifficultyLevel.EASY);
        StudentTask tomorrowAlpha = task(3, "alpha", 1, 1, 0, DifficultyLevel.EASY);
        List<StudentTask> tasks = new ArrayList<>(List.of(finite, tomorrowZulu, tomorrowAlpha));
        tasks.sort(strategy(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY));
        assertEquals(List.of(tomorrowAlpha, tomorrowZulu, finite), tasks);
    }

    @ParameterizedTest
    @EnumSource(SortingStrategy.class)
    void comparatorsAreReflexiveAntisymmetricAndTransitive(SortingStrategy strategy) {
        Comparator<StudentTask> comparator = strategy(strategy);
        List<StudentTask> tasks = List.of(
                task(1, "Alpha", 1, 1, 0, DifficultyLevel.EASY),
                task(2, "Beta", 3, 10, 50, DifficultyLevel.AVERAGE),
                task(3, "alpha", 3, 10, 50, DifficultyLevel.AVERAGE),
                task(4, "Gamma", 5, 30, 0, DifficultyLevel.DIFFICULT));

        for (StudentTask first : tasks) {
            assertEquals(0, comparator.compare(first, first));
            for (StudentTask second : tasks) {
                assertEquals(Integer.signum(comparator.compare(first, second)),
                        -Integer.signum(comparator.compare(second, first)));
                for (StudentTask third : tasks) {
                    if (comparator.compare(first, second) <= 0 && comparator.compare(second, third) <= 0) {
                        assertTrue(comparator.compare(first, third) <= 0);
                    }
                }
            }
        }
    }

    @Test
    void workloadComparatorRequiresCallerToRemoveOverdueTasks() {
        Comparator<StudentTask> comparator = strategy(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);
        StudentTask overdue = task(1, "Overdue", 0, 1, 0, DifficultyLevel.EASY);
        StudentTask upcoming = task(2, "Upcoming", 2, 1, 0, DifficultyLevel.EASY);
        assertThrows(IllegalArgumentException.class, () -> comparator.compare(overdue, upcoming));
        assertThrows(IllegalArgumentException.class, () -> comparator.compare(upcoming, overdue));
    }

    @Test
    void factoryRejectsMissingStrategy() {
        assertThrows(NullPointerException.class, () -> factory.createStrategy(null));
    }

    private Comparator<StudentTask> strategy(SortingStrategy choice) {
        // The documented date-injection fix is deferred. Bracket construction so
        // crossing midnight cannot make these tests assert against a different day.
        assumeTrue(today.equals(LocalDate.now()), "Date changed before comparator construction");
        Comparator<StudentTask> comparator = factory.createStrategy(choice);
        assumeTrue(today.equals(LocalDate.now()), "Date changed during comparator construction");
        return comparator;
    }

    private StudentTask task(int id, String title, int daysUntilDeadline,
                             double hours, int progress, DifficultyLevel difficulty) {
        return new StudentTask(id, 7, title, "", today.plusDays(daysUntilDeadline),
                hours, (byte) progress, difficulty);
    }
}
