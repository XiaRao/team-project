package use_case.holiday;
import entity.Country;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
public interface HolidayCacheDataAccessInterface {
    /** Presence of a year, even with an empty set, means retrieval is complete. */
    Map<Integer, Set<LocalDate>> findCountryYears(Country country, Set<Integer> years);
    void saveAll(Country country, Map<Integer, Set<LocalDate>> entries);
}
