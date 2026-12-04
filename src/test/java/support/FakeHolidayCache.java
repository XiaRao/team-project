package support;
import entity.Country;
import use_case.common.StorageFailure;
import use_case.holiday.HolidayCacheDataAccessInterface;
import java.time.LocalDate;
import java.util.*;
public final class FakeHolidayCache implements HolidayCacheDataAccessInterface {
    public final Map<Country, Map<Integer, Set<LocalDate>>> entries = new EnumMap<>(Country.class);
    public boolean failRead, failWrite;
    public int reads, writes;
    public Map<Integer, Set<LocalDate>> saved;
    public Country requestedCountry, savedCountry;
    public Set<Integer> requestedYears;
    @Override public Map<Integer, Set<LocalDate>> findCountryYears(Country country, Set<Integer> years) {
        reads++; requestedCountry = country; requestedYears = Set.copyOf(years);
        if (failRead) throw new StorageFailure(StorageFailure.Operation.READ, new Exception());
        Map<Integer, Set<LocalDate>> found = new HashMap<>();
        Map<Integer, Set<LocalDate>> countryEntries = entries.getOrDefault(country, Map.of());
        for (int year : years) if (countryEntries.containsKey(year)) found.put(year, Set.copyOf(countryEntries.get(year)));
        return found;
    }
    @Override public void saveAll(Country country, Map<Integer, Set<LocalDate>> staged) {
        writes++; if (failWrite) throw new StorageFailure(StorageFailure.Operation.WRITE, new Exception());
        Map<Integer, Set<LocalDate>> snapshot = new HashMap<>();
        staged.forEach((year, dates) -> snapshot.put(year, Set.copyOf(dates)));
        saved = Map.copyOf(snapshot); savedCountry = country;
        entries.computeIfAbsent(country, ignored -> new HashMap<>()).putAll(saved);
    }
}
