package integration_tests.controller_interactor;

import entity.*;
import frameworks_drivers.persistence.SqliteHolidayCache;
import interface_adapter.ViewModelManager;
import interface_adapter.monitoring.MonitoringState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import support.MutableClock;
import use_case.common.ApiFailure;
import use_case.holiday.HolidayStatus;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MonitoringIntegrationTest extends ControllerFixture {
    void sample() {
        authenticated();
        task("Overdue later", 0, "1", "0", DifficultyLevel.EASY);
        task("Overdue earlier", -1, "99", "0", DifficultyLevel.DIFFICULT);
        task("Completed overdue", -2, "1", "100", DifficultyLevel.EASY);
        task("A", 1, "1", "0", DifficultyLevel.EASY);
        task("B", 2, "8", "0", DifficultyLevel.AVERAGE);
        task("C", 3, "12", "0", DifficultyLevel.DIFFICULT);
        task("D", 4, "3", "0", DifficultyLevel.DIFFICULT);
        task("E", 5, "40", "0", DifficultyLevel.EASY);
        task("Completed upcoming", 1, "100", "100", DifficultyLevel.DIFFICULT);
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
    void independentSelectionAndOrderingReachTheViewModelAndPrompt(SortingStrategy selection,
            SortingStrategy ordering, String upcoming) {
        sample(); monitoring.open();
        int navigations = navigationEvents;
        monitoring.update(selection, ordering);
        List<String> expected = new ArrayList<>(List.of("Overdue earlier", "Overdue later"));
        expected.addAll(Arrays.asList(upcoming.split(" ")));
        assertEquals(expected, titles());
        MonitoringState state = monitoringModel.getState();
        assertEquals(selection, state.selection);
        assertEquals(ordering, state.ordering);
        assertEquals("OVERDUE", state.rows.get(0).suggestedHours);
        assertTrue(state.rows.get(1).overdue);
        assertEquals(navigations, navigationEvents, "UPDATE must not navigate");
        assertEquals(2, prompts.size());
        String prompt = prompts.get(1);
        int previous = -1;
        for (String title : expected) {
            int index = prompt.indexOf("Title: " + title + ";");
            assertTrue(index > previous); previous = index;
        }
        assertFalse(prompt.contains("Completed"));
        assertTrue(prompt.contains(selection.getDisplayName()));
        assertTrue(prompt.contains(ordering.getDisplayName()));
        assertEquals(9, users.loadUser(1).getTasks().size());
        monitoring.open();
        assertEquals(SortingStrategy.BY_DUE_DATE, monitoringModel.getState().selection);
        assertEquals(SortingStrategy.BY_DUE_DATE, monitoringModel.getState().ordering);
        assertEquals(List.of("Overdue earlier", "Overdue later", "A", "B", "C"), titles());
    }

    @ParameterizedTest @EnumSource(SortingStrategy.class)
    void caseInsensitiveTitlesBreakSelectionAndOrderingTies(SortingStrategy strategy) {
        authenticated();
        for (String title : List.of("Zebra", "beta", "Alpha", "gamma")) task(title, 3, "1", "0", DifficultyLevel.AVERAGE);
        monitoring.update(strategy, strategy);
        assertEquals(List.of("Alpha", "beta", "gamma"), titles());
    }

    @ParameterizedTest @EnumSource(SortingStrategy.class)
    void workloadLabelsAndRoundingArePresentedInEveryMode(SortingStrategy strategy) {
        authenticated();
        task("Oldest", -3, "1", "0", DifficultyLevel.EASY);
        task("beta", 0, "1", "0", DifficultyLevel.EASY);
        task("Alpha", 0, "1", "0", DifficultyLevel.EASY);
        task("Another overdue", -1, "1", "0", DifficultyLevel.EASY);
        task("Urgent", 1, "1", "99", DifficultyLevel.EASY);
        task("Rounded", 3, "2.5", "0", DifficultyLevel.EASY);
        task("Trailing zero", 4, "12", "50", DifficultyLevel.EASY);
        monitoring.update(strategy, strategy);
        assertEquals(7, titles().size());
        assertEquals(List.of("Oldest", "Another overdue", "Alpha", "beta"), titles().subList(0, 4));
        Map<String, String> hours = new HashMap<>();
        monitoringModel.getState().rows.forEach(row -> hours.put(row.task.title, row.suggestedHours));
        assertEquals("OVERDUE", hours.get("Oldest"));
        assertEquals("URGENT", hours.get("Urgent"));
        assertEquals("1.3", hours.get("Rounded"));
        assertEquals("2.0", hours.get("Trailing zero"));
    }

    @Test void workloadSelectionUsesUnroundedValuesAndDeadlineTiebreaks() {
        authenticated();
        task("A lower", 2, "1.21", "0", DifficultyLevel.EASY);
        task("Z higher", 2, "1.24", "0", DifficultyLevel.EASY);
        task("Z earlier equal", 3, "2.48", "0", DifficultyLevel.EASY);
        task("Alpha later equal", 4, "3.72", "0", DifficultyLevel.EASY);
        monitoring.update(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY,
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);
        assertEquals(List.of("Z higher", "Z earlier equal", "Alpha later equal"), titles());
        monitoringModel.getState().rows.forEach(row -> assertEquals("1.2", row.suggestedHours));
    }

    @Test void tomorrowWorkloadsAreEqualInfinitiesWithCaseInsensitiveTitleTiebreaks() {
        authenticated();
        task("Zebra", 1, "1000", "0", DifficultyLevel.DIFFICULT);
        task("beta", 1, "0.1", "99", DifficultyLevel.EASY);
        task("Alpha", 1, "1", "50", DifficultyLevel.AVERAGE);
        task("gamma", 1, "3", "0", DifficultyLevel.EASY);
        task("Later massive workload", 2, Double.toString(Double.MAX_VALUE), "0", DifficultyLevel.DIFFICULT);
        task("Completed tomorrow", 1, "1000", "100", DifficultyLevel.DIFFICULT);

        monitoring.update(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY,
                SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY);

        assertEquals(List.of("Alpha", "beta", "gamma"), titles());
        monitoringModel.getState().rows.forEach(row -> {
            assertEquals("URGENT", row.suggestedHours);
            assertFalse(row.overdue);
        });
    }

    @Test void midnightLeavesPublishedStateUntouchedUntilMonitoringIsReopened() {
        MutableClock time = new MutableClock(clock);
        clock = time;
        wire();
        authenticated();
        task("Becomes overdue", 1, "10", "0", DifficultyLevel.EASY);
        task("Becomes urgent", 2, "2", "0", DifficultyLevel.EASY);
        holidayApi = (country, year) -> { throw new ApiFailure("offline"); };
        aiApi = prompt -> "Advice " + prompts.size();
        monitoring.open();
        assertEquals("URGENT", monitoringModel.getState().rows.get(0).suggestedHours);
        assertEquals("2.0", monitoringModel.getState().rows.get(1).suggestedHours);
        List<Object> before = states();
        int stateCount = stateEvents, navigationCount = navigationEvents;

        time.setInstant(today.plusDays(1).atStartOfDay(clock.getZone()).toInstant());

        assertUnchanged(before, ViewModelManager.Screen.MONITORING, stateCount, navigationCount);
        assertEquals(1, prompts.size());
        assertEquals(1, holidayRequests.size());
        assertEquals(List.of("Unable to Retrieve Holiday Data."), warnings);

        // Due-date mode avoids the explicitly deferred workload-comparator date limitation.
        monitoring.open();
        assertEquals("OVERDUE", monitoringModel.getState().rows.get(0).suggestedHours);
        assertEquals("URGENT", monitoringModel.getState().rows.get(1).suggestedHours);
        assertEquals("Advice 2", monitoringModel.getState().comment);
        assertEquals(2, prompts.size());
        assertEquals(2, holidayRequests.size());
        assertEquals(List.of("Unable to Retrieve Holiday Data.", "Unable to Retrieve Holiday Data."), warnings);
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3})
    void fewerThanThreeUpcomingTasksAreAllDisplayed(int count) {
        authenticated();
        for (int index = 0; index < count; index++) task("Task " + index, index + 2, "1", "0", DifficultyLevel.EASY);
        monitoring.open();
        assertEquals(count, titles().size());
        assertEquals(1, prompts.size());
        if (count == 0) {
            assertTrue(prompts.get(0).contains("No incomplete tasks"));
            assertTrue(holidayRequests.isEmpty());
        }
    }

    @Test void onlyOverdueAndFullyCompletedAccountsStillReceiveAiComments() {
        authenticated(); task("Overdue", 0, "1", "0", DifficultyLevel.EASY);
        monitoring.open(); assertEquals(List.of("Overdue"), titles());
        edit.load(); editModel.setState(editModel.getState().select(1));
        edit.save(1, fields("Overdue", 0, "1", "100", DifficultyLevel.EASY));
        monitoring.open();
        assertTrue(titles().isEmpty());
        assertEquals(2, prompts.size());
        assertTrue(prompts.get(1).contains("No incomplete tasks"));
    }

    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\n\t"})
    void emptyAiResponseUsesExactErrorAndKeepsTasks(String response) {
        authenticated(); task("Task", 2, "1", "0", DifficultyLevel.EASY);
        aiApi = prompt -> response;
        monitoring.open();
        assertEquals(List.of("Task"), titles());
        assertEquals("Error: Could not retrieve comments from AI.", monitoringModel.getState().comment);
        assertEquals(ViewModelManager.Screen.MONITORING, navigation.getActiveView());
        assertTrue(warnings.isEmpty());
    }

    @Test void holidayAndAiFailuresStillOpenTheViewAndRepeatHolidayWarningUntilRecovery() {
        authenticated(); task("Task", 1, "1", "0", DifficultyLevel.EASY);
        holidayApi = (country, year) -> { throw new ApiFailure("offline"); };
        aiApi = prompt -> { throw new ApiFailure("offline"); };
        monitoring.open();
        monitoring.update(SortingStrategy.BY_DIFFICULTY_LEVEL, SortingStrategy.BY_DUE_DATE);
        assertEquals(List.of("Unable to Retrieve Holiday Data.", "Unable to Retrieve Holiday Data."), warnings);
        assertEquals(2, prompts.size());
        assertEquals(HolidayStatus.UNKNOWN, monitoringModel.getState().rows.get(0).holidayStatus);
        assertEquals("Error: Could not retrieve comments from AI.", monitoringModel.getState().comment);
        assertTrue(prompts.get(0).contains("holiday: UNKNOWN"));
        holidayApi = (country, year) -> Set.of(today.plusDays(1));
        aiApi = prompt -> "Recovered";
        monitoring.open();
        assertEquals(2, warnings.size());
        assertEquals("Recovered", monitoringModel.getState().comment);
        assertEquals(HolidayStatus.HOLIDAY, monitoringModel.getState().rows.get(0).holidayStatus);
        assertEquals(3, holidayRequests.size());
        monitoring.open(); assertEquals(3, holidayRequests.size());
    }

    @Test void cachedEmptyYearsAndHolidaysPersistAcrossCompositionRestartAndStayCountrySpecific() {
        authenticated(); task("Holiday", 2, "1", "0", DifficultyLevel.EASY);
        holidayApi = (country, year) -> country == Country.CA ? Set.of(today.plusDays(2)) : Set.of();
        monitoring.open();
        assertEquals(HolidayStatus.HOLIDAY, monitoringModel.getState().rows.get(0).holidayStatus);
        wire(); authenticate("student", "password"); monitoring.open();
        assertEquals(1, holidayRequests.size());
        logout.logOff(); register("other", "", Country.US); authenticate("other", "");
        task("No holiday", 2, "1", "0", DifficultyLevel.EASY); monitoring.open();
        assertEquals(HolidayStatus.NOT_HOLIDAY, monitoringModel.getState().rows.get(0).holidayStatus);
        wire(); authenticate("other", ""); monitoring.open();
        assertEquals(List.of("CA/" + today.plusDays(2).getYear(), "US/" + today.plusDays(2).getYear()), holidayRequests);
    }

    @Test void missingYearsAreFetchedTogetherWhileCachedAndFailedYearsAreDistinguished() {
        authenticated();
        LocalDate first = LocalDate.of(today.getYear() + 1, 1, 1);
        LocalDate second = first.plusYears(1);
        LocalDate third = first.plusYears(2);
        for (LocalDate date : List.of(first, second, third)) task(date.toString(),
                (int) java.time.temporal.ChronoUnit.DAYS.between(today, date), "1", "0", DifficultyLevel.EASY);
        AtomicInteger secondCalls = new AtomicInteger();
        holidayApi = (country, year) -> {
            if (year == second.getYear() && secondCalls.incrementAndGet() == 1) throw new ApiFailure("offline");
            return Set.of(LocalDate.of(year, 1, 1));
        };
        monitoring.open();
        assertEquals(HolidayStatus.HOLIDAY, monitoringModel.getState().rows.get(0).holidayStatus);
        assertEquals(HolidayStatus.UNKNOWN, monitoringModel.getState().rows.get(1).holidayStatus);
        assertEquals(HolidayStatus.HOLIDAY, monitoringModel.getState().rows.get(2).holidayStatus);
        assertEquals(Set.of(first.getYear(), third.getYear()), new SqliteHolidayCache(database)
                .findCountryYears(Country.CA, Set.of(first.getYear(), second.getYear(), third.getYear())).keySet());
        monitoring.open();
        assertEquals(4, holidayRequests.size());
        assertEquals(2, secondCalls.get());
        assertEquals(HolidayStatus.HOLIDAY, monitoringModel.getState().rows.get(1).holidayStatus);
        assertEquals(1, warnings.size());
    }
}
