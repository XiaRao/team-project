package entity;

import java.util.Comparator;

/**
 * Orders student tasks by difficulty, with the most difficult tasks first.
 *
 * <p>This ordering relies on the declaration order in {@link DifficultyLevel}:
 * DIFFICULT, AVERAGE, then EASY. Changing that order changes this comparator's
 * difficulty ranking.
 *
 * <p>Tasks with equal difficulty are ordered by earlier deadline, then by
 * task title ignoring case.
 *
 * <p>This comparator only orders tasks. Callers are responsible for task
 * selection and for filtering completed or overdue tasks when appropriate.
 */
public class SortingByDifficultyLevel implements Comparator<StudentTask> {

  /**
   * Creates a difficulty comparator.
   *
   * <p>Package access allows construction by
   * {@link StudentTaskSortingStrategyFactory} within the entity package.
   */
  SortingByDifficultyLevel() {
  }

  /**
   * Compares two tasks by difficulty, then deadline, then title.
   *
   * @param first  the nonnull first task to compare
   * @param second the nonnull second task to compare
   * @return a negative value if first comes before second, a positive value
   *     if first comes after second, or zero if all sorting keys are equal
   * @throws NullPointerException if either task is null
   */
  @Override
  public int compare(StudentTask first, StudentTask second) {
    int difficultyComparison = first.getDifficultyLevel().compareTo(second.getDifficultyLevel());

    if (difficultyComparison != 0) {
      return difficultyComparison;
    } else {
      // Reuse the deadline and case-insensitive title tie-breakers.
      int dueDateComparison = (new SortingByDueDateStrategy()).compare(first, second);
      return dueDateComparison;
    }
  }
}
