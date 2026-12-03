package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class SuggestedHoursToWorkPerDayTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @ParameterizedTest
    @CsvSource({
            "10.0, 0, 3, 5.00000",
            "12.5, 20, 5, 2.50000",
            "8.0, 75, 3, 1.00000",
            "6.0, 99, 4, 0.02000",
            "1.0, 0, 4, 0.33333",
            "1.234565, 0, 2, 1.23457",
            "1.234564, 0, 2, 1.23456",
            "0.000005, 0, 2, 0.00001",
            "0.000004, 0, 2, 0.00000"
    })
    void calculatesRemainingWorkExcludingBothEndpointDaysAndRoundsDisplayHalfUp(
            double hours, int progress, int daysUntilDeadline, String expected) {
        StudentTask task = task(hours, progress, TODAY.plusDays(daysUntilDeadline));
        BigDecimal display = SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDayForDisplay(task, TODAY);

        assertEquals(new BigDecimal(expected), display);
        assertEquals(expected, display.toPlainString());
        assertEquals(5, display.scale());
    }

    @Test
    void doubleApiRetainsPrecisionBeyondFiveDisplayPlaces() {
        StudentTask task = task(1, 0, TODAY.plusDays(4));
        assertEquals(1.0 / 3.0,
                SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(task, TODAY), 1.0e-15);
    }

    @Test
    void tomorrowHasInfiniteNumericWorkloadAndNoFiniteDecimalDisplay() {
        StudentTask task = task(0.5, 99, TODAY.plusDays(1));
        assertEquals(Double.POSITIVE_INFINITY,
                SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(task, TODAY));
        assertThrows(IllegalArgumentException.class,
                () -> SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDayForDisplay(task, TODAY));
    }

    @ParameterizedTest
    @ValueSource(ints = {-365, -1, 0})
    void bothCalculationApisRejectTodayAndPastDeadlines(int offset) {
        StudentTask overdue = task(10, 0, TODAY.plusDays(offset));
        assertThrows(IllegalArgumentException.class,
                () -> SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(overdue, TODAY));
        assertThrows(IllegalArgumentException.class,
                () -> SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDayForDisplay(overdue, TODAY));
    }

    @ParameterizedTest
    @CsvSource({
            "2024-02-28, 2024-03-01, 10.00000",
            "2024-02-28, 2024-03-02, 5.00000",
            "2026-12-31, 2027-01-02, 10.00000",
            "2026-04-30, 2026-05-03, 5.00000"
    })
    void usesCalendarDaysAcrossLeapDaysMonthsAndYears(String reference, String deadline, String expected) {
        StudentTask task = task(10, 0, LocalDate.parse(deadline));
        assertEquals(new BigDecimal(expected),
                SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDayForDisplay(
                        task, LocalDate.parse(reference)));
    }

    @Test
    void comparisonUsesRemainingProgressRatherThanOnlyEstimatedHours() {
        StudentTask nearlyDone = task(100, 99, TODAY.plusDays(3));
        StudentTask smallerButUnstarted = task(10, 0, TODAY.plusDays(3));
        assertTrue(SuggestedHoursToWorkPerDay.compareWorkloads(nearlyDone, smallerButUnstarted, TODAY) < 0);
        assertTrue(SuggestedHoursToWorkPerDay.compareWorkloads(smallerButUnstarted, nearlyDone, TODAY) > 0);
    }

    @Test
    void comparisonDistinguishesWorkloadsWithSameRoundedDisplay() {
        StudentTask smaller = task(1.000001, 0, TODAY.plusDays(2));
        StudentTask larger = task(1.000002, 0, TODAY.plusDays(2));
        assertEquals(SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDayForDisplay(smaller, TODAY),
                SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDayForDisplay(larger, TODAY));
        assertTrue(SuggestedHoursToWorkPerDay.compareWorkloads(smaller, larger, TODAY) < 0);
    }

    @Test
    void comparisonRecognizesEqualRecurringQuotientsWithoutDivisionRounding() {
        StudentTask oneThird = task(1, 0, TODAY.plusDays(4));
        StudentTask twoSixths = task(2, 0, TODAY.plusDays(7));
        assertEquals(0, SuggestedHoursToWorkPerDay.compareWorkloads(oneThird, twoSixths, TODAY));
    }

    @Test
    void infinityOutranksLargestFiniteWorkloadAndTwoInfinitiesCompareEqually() {
        StudentTask tomorrow = task(Double.MIN_VALUE, 99, TODAY.plusDays(1));
        StudentTask anotherTomorrow = task(Double.MAX_VALUE, 0, TODAY.plusDays(1));
        StudentTask largestFinite = task(Double.MAX_VALUE, 0, TODAY.plusDays(2));
        assertTrue(SuggestedHoursToWorkPerDay.compareWorkloads(tomorrow, largestFinite, TODAY) > 0);
        assertTrue(SuggestedHoursToWorkPerDay.compareWorkloads(largestFinite, tomorrow, TODAY) < 0);
        assertEquals(0, SuggestedHoursToWorkPerDay.compareWorkloads(tomorrow, anotherTomorrow, TODAY));
        assertEquals(Double.MAX_VALUE,
                SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(largestFinite, TODAY));
    }

    @Test
    void comparisonDoesNotOverflowForLargestEstimates() {
        StudentTask larger = task(Double.MAX_VALUE, 0, TODAY.plusDays(3));
        StudentTask smaller = task(Double.MAX_VALUE, 0, TODAY.plusDays(4));
        assertTrue(SuggestedHoursToWorkPerDay.compareWorkloads(larger, smaller, TODAY) > 0);
        assertTrue(Double.isFinite(SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(larger, TODAY)));
    }

    @Test
    void exactComparisonDistinguishesTinyWorkloadsEvenWhenDoubleApiUnderflows() {
        StudentTask larger = task(Double.MIN_VALUE, 0, TODAY.plusDays(4));
        StudentTask smaller = task(Double.MIN_VALUE, 0, TODAY.plusDays(5));
        assertEquals(0.0, SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(larger, TODAY));
        assertEquals(0.0, SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(smaller, TODAY));
        assertTrue(SuggestedHoursToWorkPerDay.compareWorkloads(larger, smaller, TODAY) > 0);
    }

    @Test
    void comparisonRejectsOverdueTaskInEitherPosition() {
        StudentTask overdue = task(10, 0, TODAY);
        StudentTask upcoming = task(10, 0, TODAY.plusDays(3));
        assertThrows(IllegalArgumentException.class,
                () -> SuggestedHoursToWorkPerDay.compareWorkloads(overdue, upcoming, TODAY));
        assertThrows(IllegalArgumentException.class,
                () -> SuggestedHoursToWorkPerDay.compareWorkloads(upcoming, overdue, TODAY));
    }

    private static StudentTask task(double hours, int progress, LocalDate deadline) {
        return new StudentTask(1, 7, "Task", "", deadline, hours, (byte) progress, DifficultyLevel.AVERAGE);
    }
}
