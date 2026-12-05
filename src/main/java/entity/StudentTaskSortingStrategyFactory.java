package entity;

import java.util.Comparator;

/**
 * Creates student-task comparators for the available {@link SortingStrategy} choices.
 *
 * <p>Centralizes concrete comparator construction so callers can depend on the
 * {@link Comparator} interface.
 *
 * <p>The returned comparators define ordering only. Callers remain responsible
 * for selecting tasks, filtering them, and applying limits such as the top three.
 *
 * <p>When adding a new SortingStrategy choice, add its corresponding comparator
 * mapping in {@link #createStrategy(SortingStrategy)}.
 */
public class StudentTaskSortingStrategyFactory {

  /**
   * Creates a factory for student-task sorting comparators.
   */
  public StudentTaskSortingStrategyFactory() {
  }

  /**
   * Creates a new comparator implementing the requested ordering strategy.
   *
   * <p>Due-date ordering places earlier deadlines first, difficulty ordering
   * places harder tasks first, and workload ordering places larger suggested
   * daily workloads first. The comparator implementations provide the deadline
   * and case-insensitive task-title tie-breakers.
   *
   * <p>The workload comparator captures the current date when created and
   * requires task deadlines strictly after that reference date. Create a new
   * comparator when prioritizing tasks for a different day.
   *
   * @param strategy the nonnull ordering strategy to instantiate
   * @return a new student-task comparator for the requested strategy
   * @throws NullPointerException          if strategy is null
   * @throws UnsupportedOperationException if the strategy has no implemented mapping
   */
  public Comparator<StudentTask> createStrategy(SortingStrategy strategy) {
    switch (strategy) {
      case BY_DUE_DATE:
        return new SortingByDueDateStrategy();
      case BY_DIFFICULTY_LEVEL:
        return new SortingByDifficultyLevel();
      case BY_SUGGESTED_HOURS_TO_WORK_PER_DAY:
        return new SortingBySuggestedHoursToWorkPerDayStrategy();
      default:
        // Reject strategy choices that have not been mapped to a comparator.
        throw new UnsupportedOperationException("Not implemented yet");
    }
  }
}