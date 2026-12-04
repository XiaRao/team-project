package frameworks_drivers;

import entity.Country;
import frameworks_drivers.persistence.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.StorageFailure;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;

import static frameworks_drivers.JdbcTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SqliteHolidayCacheTest {
    static final String YEARS = "SELECT 1 FROM holiday_years WHERE country=? AND year=?";
    static final String DATES = "SELECT date FROM holiday_dates WHERE country=? AND year=?";
    static final String INSERT_YEAR = "INSERT INTO holiday_years(country,year) VALUES(?,?)";
    static final String INSERT_DATE = "INSERT INTO holiday_dates(country,year,date) VALUES(?,?,?)";
    final Connection connection = mock(Connection.class);
    final SqliteDatabase database = database(connection);
    final SqliteHolidayCache cache = new SqliteHolidayCache(database);

    @Test void lookupDistinguishesCachedDatesEmptyYearsAndMissingYearsAndBindsTheCountry() throws Exception {
        PreparedStatement markers = statement(connection, YEARS), dates = statement(connection, DATES);
        ResultSet first = rows(new Object[]{1}), second = rows(new Object[]{1}), missing = rows();
        ResultSet holidays = rows(new Object[]{"2030-01-01"}, new Object[]{"2030-01-01"}, new Object[]{"2030-12-25"});
        ResultSet empty = rows();
        when(markers.executeQuery()).thenReturn(first, second, missing);
        when(dates.executeQuery()).thenReturn(holidays, empty);
        Map<Integer, Set<LocalDate>> found = cache.findCountryYears(Country.US,
                new LinkedHashSet<>(List.of(2030, 2031, 2032)));
        assertEquals(Map.of(2030, Set.of(LocalDate.of(2030, 1, 1), LocalDate.of(2030, 12, 25)), 2031, Set.of()), found);
        assertFalse(found.containsKey(2032));
        verify(markers, times(3)).setString(1, "US"); verify(dates, times(2)).setString(1, "US");
        org.mockito.ArgumentCaptor<Integer> requested = org.mockito.ArgumentCaptor.forClass(Integer.class);
        verify(markers, times(3)).setInt(eq(2), requested.capture());
        assertEquals(List.of(2030, 2031, 2032), requested.getAllValues());
        verify(dates).setInt(2, 2030); verify(dates).setInt(2, 2031);
        verify(markers, times(3)).close(); verify(dates, times(2)).close();
        verify(database, times(1)).read(any()); verify(database, never()).write(any());
    }

    @Test void missingYearNeverQueriesOrInventsHolidayDates() throws Exception {
        PreparedStatement markers = statement(connection, YEARS);
        assertTrue(cache.findCountryYears(Country.CA, Set.of(2030)).isEmpty());
        verify(markers).setString(1, "CA"); verify(markers).setInt(2, 2030);
        verify(connection, never()).prepareStatement(DATES);
    }

    @Test void emptyYearSelectionNeedsNoJdbcStatements() {
        assertTrue(cache.findCountryYears(Country.CA, Set.of()).isEmpty());
        verifyNoInteractions(connection);
    }

    @ParameterizedTest @NullSource @ValueSource(strings = {"invalid", "2031-01-01"})
    void corruptCachedDatesAreReadFailuresInsteadOfConfirmedNonHolidays(String value) throws Exception {
        PreparedStatement marker = statement(connection, YEARS, new Object[]{1});
        PreparedStatement dates = statement(connection, DATES, new Object[]{value});
        StorageFailure failure = assertThrows(StorageFailure.class, () -> cache.findCountryYears(Country.CA, Set.of(2030)));
        assertEquals(StorageFailure.Operation.READ, failure.operation); assertNotNull(failure.getCause());
        verify(marker).close(); verify(dates).close(); verify(database, never()).write(any());
    }

    @ParameterizedTest @ValueSource(strings = {"marker", "dates"})
    void retrievalFailureRetainsItsCauseAndDoesNotBecomeACacheMiss(String stage) throws Exception {
        PreparedStatement marker = statement(connection, YEARS, new Object[]{1});
        PreparedStatement dates = statement(connection, DATES);
        SQLException cause = new SQLException("read failed");
        when((stage.equals("marker") ? marker : dates).executeQuery()).thenThrow(cause);
        StorageFailure failure = assertThrows(StorageFailure.class, () -> cache.findCountryYears(Country.CA, Set.of(2030)));
        assertEquals(StorageFailure.Operation.READ, failure.operation); assertSame(cause, failure.getCause());
    }

    @Test void savingAllYearsUsesOneWriteAndIncludesMarkersForSuccessfulEmptyYears() throws Exception {
        PreparedStatement markers = statement(connection, INSERT_YEAR), dates = statement(connection, INSERT_DATE);
        LocalDate first = LocalDate.of(2030, 1, 1), second = LocalDate.of(2030, 12, 25);
        Map<Integer, Set<LocalDate>> entries = new LinkedHashMap<>();
        entries.put(2030, Set.of(first, second)); entries.put(2031, Set.of());
        cache.saveAll(Country.US, entries);
        verify(database, times(1)).write(any()); verify(database, never()).read(any());
        verify(markers, times(2)).setString(1, "US"); verify(markers).setInt(2, 2030); verify(markers).setInt(2, 2031);
        verify(markers, times(2)).executeUpdate(); verify(markers, times(2)).close();
        verify(dates, times(2)).setString(1, "US"); verify(dates, times(2)).setInt(2, 2030);
        verify(dates).setString(3, "2030-01-01"); verify(dates).setString(3, "2030-12-25");
        verify(dates, times(2)).executeUpdate(); verify(dates, times(2)).close();
        org.mockito.InOrder order = inOrder(markers, dates);
        order.verify(markers).executeUpdate(); order.verify(dates).executeUpdate();
        assertEquals(Set.of(first, second), entries.get(2030), "Persistence must not mutate the proposed entries");
    }

    @Test void emptySaveDoesNotExecuteJdbcStatements() {
        cache.saveAll(Country.CA, Map.of()); verifyNoInteractions(connection);
    }

    @Test void dateFromTheWrongYearAbortsTheWriteBeforeInsertingThatDate() throws Exception {
        PreparedStatement marker = statement(connection, INSERT_YEAR);
        StorageFailure failure = assertThrows(StorageFailure.class, () ->
                cache.saveAll(Country.CA, Map.of(2030, Set.of(LocalDate.of(2031, 1, 1)))));
        assertEquals(StorageFailure.Operation.WRITE, failure.operation);
        verify(marker).executeUpdate(); verify(connection, never()).prepareStatement(INSERT_DATE);
    }

    @ParameterizedTest @ValueSource(strings = {"marker", "dates"})
    void insertionFailureAbortsTheSingleBatchAndRetainsItsCause(String stage) throws Exception {
        PreparedStatement marker = statement(connection, INSERT_YEAR), dates = statement(connection, INSERT_DATE);
        SQLException cause = new SQLException("insert rejected");
        when((stage.equals("marker") ? marker : dates).executeUpdate()).thenThrow(cause);
        StorageFailure failure = assertThrows(StorageFailure.class, () ->
                cache.saveAll(Country.CA, Map.of(2030, Set.of(LocalDate.of(2030, 1, 1)))));
        assertEquals(StorageFailure.Operation.WRITE, failure.operation); assertSame(cause, failure.getCause());
        verify(database, times(1)).write(any()); verify(database, never()).read(any());
        if (stage.equals("marker")) verify(dates, never()).executeUpdate();
        verify(stage.equals("marker") ? marker : dates).close();
    }
}
