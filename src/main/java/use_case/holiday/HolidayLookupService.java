package use_case.holiday;
import use_case.common.ApiFailure;
import entity.Country;
import entity.Holidays;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
public final class HolidayLookupService implements HolidayLookupBoundary {
    private final HolidayCacheDataAccessInterface cache;
    private final HolidayApiBoundary api;
    public HolidayLookupService(HolidayCacheDataAccessInterface cache, HolidayApiBoundary api) {
        this.cache = cache; this.api = api;
    }
    @Override public HolidayLookupResult lookup(Country country, Collection<LocalDate> deadlines) {
        if (deadlines.isEmpty()) return new HolidayLookupResult(Collections.emptyMap(), false);
        Set<Integer> years = deadlines.stream().map(LocalDate::getYear).collect(Collectors.toCollection(TreeSet::new));
        Map<Integer, Set<LocalDate>> known = new HashMap<>(cache.findCountryYears(country, years));
        Map<Integer, Set<LocalDate>> staged = new LinkedHashMap<>();
        boolean unavailable = false;
        for (int year : years) {
            if (!known.containsKey(year)) {
                try { staged.put(year, Set.copyOf(api.fetchCountryHolidays(country, year))); }
                catch (ApiFailure failure) { unavailable = true; }
            }
        }
        if (!staged.isEmpty()) cache.saveAll(country, staged);
        known.putAll(staged); // Publish only after the entire cache transaction succeeds.
        Holidays dates = new Holidays();
        known.values().forEach(values -> values.forEach(date -> dates.addHoliday(country, date)));
        Map<LocalDate, HolidayStatus> statuses = new LinkedHashMap<>();
        for (LocalDate deadline : deadlines) {
            statuses.put(deadline, !known.containsKey(deadline.getYear()) ? HolidayStatus.UNKNOWN
                    : dates.isHoliday(country, deadline) ? HolidayStatus.HOLIDAY : HolidayStatus.NOT_HOLIDAY);
        }
        return new HolidayLookupResult(statuses, unavailable);
    }
}
