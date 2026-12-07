package usecase.support;

import entity.Country;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import usecase.common.StorageFailure;
import usecase.holiday.HolidayLookupBoundary;
import usecase.holiday.HolidayLookupResult;
import usecase.holiday.HolidayStatus;

/** Configurable holiday output without running the real service, cache, or API. */
public final class FakeHolidayLookup implements HolidayLookupBoundary {
    public final Map<LocalDate, HolidayStatus> statuses = new HashMap<>();
    public boolean unavailable;
    public StorageFailure.Operation failure;
    public int calls;
    public Country requestedCountry;
    public List<LocalDate> requestedDates = List.of();

    @Override public HolidayLookupResult lookup(Country country, Collection<LocalDate> dates) {
        calls++;
        requestedCountry = country;
        requestedDates = List.copyOf(dates);
        if (failure != null) throw new StorageFailure(failure, new Exception("holiday storage"));
        Map<LocalDate, HolidayStatus> result = new HashMap<>();
        for (LocalDate date : dates) result.put(date, statuses.getOrDefault(date, HolidayStatus.NOT_HOLIDAY));
        return new HolidayLookupResult(result, unavailable);
    }
}
