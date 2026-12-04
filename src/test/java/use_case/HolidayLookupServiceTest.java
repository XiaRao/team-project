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
}
