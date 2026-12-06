package entity;

import java.util.Comparator;

/**
 * Orders student tasks by earliest deadline, then by task title ignoring case.
 *
 * <p>Task selection, filtering, and display limits remain the caller's
 * responsibility.
 *
 * <p>This ordering also supplies the deadline and title tie-breakers used by
 * {@link SortingByDifficultyLevel} and
 * {@link SortingBySuggestedHoursToWorkPerDayStrategy}.
 */
public class SortingByDueDateStrategy implements Comparator<StudentTask> {

  /**
   * Creates a due-date comparator.
   *
   * <p>Package access allows the entity factory and other entity comparators
   * to construct this comparator.
   */
  SortingByDueDateStrategy() {
  }

  /**
   * Compares two tasks by deadline, then by case-insensitive task title.
   *
   * @param first  the nonnull first task to compare
   * @param second the nonnull second task to compare
   * @return a negative value if first comes before second, a positive value
   *     if first comes after second, or zero if their deadlines and
   *     case-insensitive titles are equal
   * @throws NullPointerException if either task is null
   */
  @Override
  public int compare(StudentTask first, StudentTask second) {
    int deadlineComparison = first.getDeadline().compareTo(second.getDeadline());

    if (deadlineComparison != 0) {
      return deadlineComparison;
    } else {
      int titleComparison = first.getTitle().compareToIgnoreCase(second.getTitle());
      return titleComparison;
    }
  }
}
