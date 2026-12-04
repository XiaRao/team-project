package use_case.support;
import entity.Country;
import use_case.common.StorageFailure;
import use_case.holiday.HolidayCacheDataAccessInterface;
import java.time.LocalDate;
import java.util.*;
public final class FakeHolidayCache implements HolidayCacheDataAccessInterface {
    public final Map<Integer, Set<LocalDate>> entries = new HashMap<>();
    public boolean failRead, failWrite;
    public int reads, writes;
    public Map<Integer, Set<LocalDate>> saved;
    @Override public Map<Integer, Set<LocalDate>> findCountryYears(Country country, Set<Integer> years) {
        reads++; if (failRead) throw new StorageFailure(StorageFailure.Operation.READ, new Exception());
        Map<Integer, Set<LocalDate>> found = new HashMap<>();
        for (int year : years) if (entries.containsKey(year)) found.put(year, Set.copyOf(entries.get(year)));
        return found;
    }
    @Override public void saveAll(Country country, Map<Integer, Set<LocalDate>> staged) {
        writes++; if (failWrite) throw new StorageFailure(StorageFailure.Operation.WRITE, new Exception());
        saved = Map.copyOf(staged); entries.putAll(staged);
    }
}
