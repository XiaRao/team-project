package use_case;
import use_case.common.ApiFailure;
import entity.Country;
import org.junit.jupiter.api.Test;
import support.FakeHolidayCache;
import use_case.common.StorageFailure;
import use_case.holiday.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class HolidayLookupServiceTest {
    @Test void emptyDeadlinesSkipCacheAndApi() {
        FakeHolidayCache cache = new FakeHolidayCache();
        HolidayLookupResult result = new HolidayLookupService(cache, (country, year) -> { fail("No API call expected"); return null; }).lookup(Country.CA, List.of());
        assertTrue(result.statusByDate.isEmpty()); assertFalse(result.unavailable); assertEquals(0, cache.reads);
        assertEquals(0, cache.writes);
    }
    @Test void successfulEmptyYearsAreReusedEvenByANewServiceInstance() {
        FakeHolidayCache cache = new FakeHolidayCache(); AtomicInteger calls = new AtomicInteger();
        HolidayApiBoundary api = (country, year) -> { calls.incrementAndGet(); return Set.of(); };
        LocalDate deadline = LocalDate.of(2026, 12, 25);
        new HolidayLookupService(cache, api).lookup(Country.CA, List.of(deadline));
        HolidayLookupResult result = new HolidayLookupService(cache, api).lookup(Country.CA, List.of(deadline));
        assertEquals(1, calls.get()); assertEquals(1, cache.writes); assertEquals(HolidayStatus.NOT_HOLIDAY, result.statusByDate.get(deadline));
    }
    @Test void multipleYearsAreSavedOnceAndFailedYearsStayUnknownAndAreRetried() {
        FakeHolidayCache cache = new FakeHolidayCache(); List<Integer> calls = new ArrayList<>();
        LocalDate first = LocalDate.of(2026,12,25), second = LocalDate.of(2027,1,1), third = LocalDate.of(2028,1,1);
        HolidayApiBoundary api = (country, year) -> {
            calls.add(year); if (year == 2027) throw new ApiFailure("fail"); return Set.of(year == 2026 ? first : third);
        };
        HolidayLookupService service = new HolidayLookupService(cache, api);
        HolidayLookupResult result = service.lookup(Country.CA, List.of(first, second, third));
        assertTrue(result.unavailable); assertEquals(HolidayStatus.HOLIDAY, result.statusByDate.get(first));
        assertEquals(HolidayStatus.UNKNOWN, result.statusByDate.get(second)); assertEquals(Set.of(2026,2028), cache.saved.keySet());
        assertEquals(HolidayStatus.HOLIDAY, result.statusByDate.get(third));
        assertEquals(Country.CA, cache.savedCountry);
        assertEquals(Set.of(first), cache.saved.get(2026));
        assertEquals(Set.of(third), cache.saved.get(2028));
        assertEquals(1, cache.writes); calls.clear(); service.lookup(Country.CA, List.of(first,second,third)); assertEquals(List.of(2027), calls);
    }
    @Test void cacheReadFailurePreventsApiAndWrites() {
        FakeHolidayCache cache = new FakeHolidayCache(); cache.failRead = true;
        StorageFailure failure = assertThrows(StorageFailure.class, () -> new HolidayLookupService(cache, (country, year) -> {
            fail("No API after cache failure"); return null;
        }).lookup(Country.CA, List.of(LocalDate.now())));
        assertEquals(StorageFailure.Operation.READ, failure.operation); assertEquals(0, cache.writes);
    }
    @Test void cacheWriteFailureDoesNotPublishStagedYears() {
        FakeHolidayCache cache = new FakeHolidayCache(); cache.failWrite = true;
        StorageFailure failure = assertThrows(StorageFailure.class, () -> new HolidayLookupService(cache, (country, year) -> Set.of())
                .lookup(Country.CA, List.of(LocalDate.of(2026,1,1), LocalDate.of(2027,1,1))));
        assertEquals(StorageFailure.Operation.WRITE, failure.operation); assertTrue(cache.entries.isEmpty());
    }

    @Test void cachedHolidaysAndEmptyYearsSkipApiAndWrites() {
        FakeHolidayCache cache = new FakeHolidayCache();
        LocalDate holiday = LocalDate.of(2026, 12, 25);
        LocalDate ordinary = holiday.plusDays(1);
        LocalDate emptyYear = LocalDate.of(2027, 1, 1);
        cache.entries.put(Country.CA, Map.of(2026, Set.of(holiday), 2027, Set.of()));
        HolidayLookupResult result = new HolidayLookupService(cache, (country, year) -> {
            fail("Cached years must not request the API");
            return null;
        }).lookup(Country.CA, List.of(holiday, ordinary, holiday, emptyYear));

        assertEquals(Map.of(holiday, HolidayStatus.HOLIDAY, ordinary, HolidayStatus.NOT_HOLIDAY,
                emptyYear, HolidayStatus.NOT_HOLIDAY), result.statusByDate);
        assertFalse(result.unavailable);
        assertEquals(Country.CA, cache.requestedCountry);
        assertEquals(Set.of(2026, 2027), cache.requestedYears);
        assertEquals(1, cache.reads);
        assertEquals(0, cache.writes);
    }

    @Test void onlyMissingYearsAreRequestedAndCached() {
        FakeHolidayCache cache = new FakeHolidayCache();
        LocalDate cached = LocalDate.of(2026, 12, 25);
        LocalDate missing = LocalDate.of(2027, 1, 1);
        cache.entries.put(Country.CA, new HashMap<>(Map.of(2026, Set.of(cached))));
        List<Integer> years = new ArrayList<>();
        HolidayLookupResult result = new HolidayLookupService(cache, (country, year) -> {
            assertEquals(Country.CA, country);
            years.add(year);
            return Set.of(missing);
        }).lookup(Country.CA, List.of(cached, missing, missing.plusDays(1)));

        assertEquals(List.of(2027), years);
        assertEquals(Map.of(2027, Set.of(missing)), cache.saved);
        assertEquals(Set.of(2026, 2027), cache.entries.get(Country.CA).keySet());
        assertEquals(HolidayStatus.HOLIDAY, result.statusByDate.get(cached));
        assertEquals(HolidayStatus.HOLIDAY, result.statusByDate.get(missing));
        assertEquals(HolidayStatus.NOT_HOLIDAY, result.statusByDate.get(missing.plusDays(1)));
        assertFalse(result.unavailable);
        assertEquals(1, cache.writes);
    }

    @Test void countriesHaveIndependentCacheEntriesForTheSameYear() {
        FakeHolidayCache cache = new FakeHolidayCache();
        LocalDate deadline = LocalDate.of(2026, 7, 1);
        List<Country> countries = new ArrayList<>();
        HolidayLookupService service = new HolidayLookupService(cache, (country, year) -> {
            assertEquals(2026, year);
            countries.add(country);
            return country == Country.CA ? Set.of(deadline) : Set.of();
        });

        assertEquals(HolidayStatus.HOLIDAY, service.lookup(Country.CA, List.of(deadline)).statusByDate.get(deadline));
        assertEquals(HolidayStatus.NOT_HOLIDAY, service.lookup(Country.US, List.of(deadline)).statusByDate.get(deadline));
        assertEquals(HolidayStatus.HOLIDAY, service.lookup(Country.CA, List.of(deadline)).statusByDate.get(deadline));
        assertEquals(HolidayStatus.NOT_HOLIDAY, service.lookup(Country.US, List.of(deadline)).statusByDate.get(deadline));

        assertEquals(List.of(Country.CA, Country.US), countries);
        assertEquals(2, cache.writes);
        assertEquals(Set.of(deadline), cache.entries.get(Country.CA).get(2026));
        assertTrue(cache.entries.get(Country.US).get(2026).isEmpty());
    }

    @Test void apiFailuresDoNotWriteAndFailedYearsAreRetriedUntilSuccessful() {
        FakeHolidayCache cache = new FakeHolidayCache();
        LocalDate deadline = LocalDate.of(2026, 12, 25);
        AtomicInteger calls = new AtomicInteger();
        HolidayLookupService service = new HolidayLookupService(cache, (country, year) -> {
            if (calls.incrementAndGet() == 1) throw new ApiFailure("unavailable");
            return Set.of(deadline);
        });

        HolidayLookupResult failed = service.lookup(Country.CA, List.of(deadline));
        assertEquals(HolidayStatus.UNKNOWN, failed.statusByDate.get(deadline));
        assertTrue(failed.unavailable);
        assertEquals(0, cache.writes);
        assertTrue(cache.entries.isEmpty());

        HolidayLookupResult recovered = service.lookup(Country.CA, List.of(deadline));
        assertEquals(HolidayStatus.HOLIDAY, recovered.statusByDate.get(deadline));
        assertFalse(recovered.unavailable);
        service.lookup(Country.CA, List.of(deadline));
        assertEquals(2, calls.get());
        assertEquals(1, cache.writes);
    }

    @Test void failedBatchWritePreservesPreviouslyCachedYears() {
        FakeHolidayCache cache = new FakeHolidayCache();
        LocalDate cached = LocalDate.of(2025, 12, 25);
        Map<Integer, Set<LocalDate>> committed = Map.of(2025, Set.of(cached));
        cache.entries.put(Country.CA, new HashMap<>(committed));
        cache.failWrite = true;
        List<Integer> fetched = new ArrayList<>();
        HolidayLookupService service = new HolidayLookupService(cache, (country, year) -> {
            fetched.add(year);
            return Set.of(LocalDate.of(year, 1, 1));
        });

        StorageFailure failure = assertThrows(StorageFailure.class, () -> service.lookup(Country.CA,
                List.of(cached, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1))));

        assertEquals(StorageFailure.Operation.WRITE, failure.operation);
        assertEquals(List.of(2026, 2027), fetched);
        assertEquals(1, cache.writes);
        assertEquals(committed, cache.entries.get(Country.CA));
        assertNull(cache.saved);
    }
}
