package entity;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Calculates suggested daily workloads using a supplied reference date.
 * Use the decimal display method for finite values; ranking remains unrounded.
 * Callers supply incomplete tasks and handle task selection and presentation.
 */
public class SuggestedHoursToWorkPerDay {
  private static final int DISPLAY_SCALE = 1;

  /**
   * Returns a daily workload as a double, or positive infinity for a task
   * due tomorrow. Rejects tasks due today or earlier. Use the decimal display
   * method for one-decimal-place rounding and the comparator for exact ranking.
   */
  public static double getSuggestedHoursToWorkPerDay(StudentTask task, LocalDate today) {
    long daysLeft = getDaysLeft(task, today);
    if (daysLeft == 1) {
      return Double.POSITIVE_INFINITY;
    }
    return getRemainingHours(task).divide(
        BigDecimal.valueOf(daysLeft - 1), MathContext.DECIMAL128).doubleValue();
  }

  /**
   * Returns a finite workload in hours with scale one and HALF_UP rounding.
   * Use toPlainString() for display. Requires a deadline later than tomorrow.
   */
  public static BigDecimal getSuggestedHoursToWorkPerDayForDisplay(
      StudentTask task, LocalDate today) {
    long daysLeft = getDaysLeft(task, today);
    if (daysLeft == 1) {
      throw new IllegalArgumentException("Tasks due tomorrow have infinite suggested workload.");
    }
    return divideForDisplay(task, daysLeft);
  }

  /**
   * Compares ascending workloads exactly, including tomorrow's infinite workload.
   */
  static int compareWorkloads(StudentTask first, StudentTask second, LocalDate today) {
    long firstDaysLeft = getDaysLeft(first, today);
    long secondDaysLeft = getDaysLeft(second, today);
    if (firstDaysLeft == 1 || secondDaysLeft == 1) {
      return Boolean.compare(firstDaysLeft == 1, secondDaysLeft == 1);
    }

    // Cross-multiplication preserves ties without rounding recurring quotients.
    BigDecimal firstCrossProduct = getRemainingHours(first)
        .multiply(BigDecimal.valueOf(secondDaysLeft - 1));
    BigDecimal secondCrossProduct = getRemainingHours(second)
        .multiply(BigDecimal.valueOf(firstDaysLeft - 1));
    return firstCrossProduct.compareTo(secondCrossProduct);
  }

  private static BigDecimal getRemainingHours(StudentTask task) {
    int remainingPercentage = 100 - task.getCompletionProgress();
    return BigDecimal.valueOf(task.getEstimatedHoursToCompleteTask())
        .multiply(BigDecimal.valueOf(remainingPercentage))
        .movePointLeft(2);
  }

  private static BigDecimal divideForDisplay(StudentTask task, long daysLeft) {
    return getRemainingHours(task).divide(
        BigDecimal.valueOf(daysLeft - 1), DISPLAY_SCALE, RoundingMode.HALF_UP);
  }

  private static long getDaysLeft(StudentTask task, LocalDate today) {
    long daysLeft = ChronoUnit.DAYS.between(today, task.getDeadline());
    if (daysLeft <= 0) {
      throw new IllegalArgumentException(
          "Task is OVERDUE! Deadline of the task should not be on or before today.");
    }
    return daysLeft;
  }
}
