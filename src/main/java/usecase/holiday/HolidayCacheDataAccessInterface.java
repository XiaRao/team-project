package usecase.holiday;

import entity.Country;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

/** Provides persistent caching of holiday dates grouped by country and year. */
public interface HolidayCacheDataAccessInterface {
  /**
   * Presence of a year, even with an empty set, means retrieval is complete.
   */
  Map<Integer, Set<LocalDate>> findCountryYears(Country country, Set<Integer> years);

  /** Saves complete holiday results for the supplied country and years. */
  void saveAll(Country country, Map<Integer, Set<LocalDate>> entries);
}
