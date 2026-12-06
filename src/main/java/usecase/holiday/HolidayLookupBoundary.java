package usecase.holiday;

import entity.Country;
import java.time.LocalDate;
import java.util.Collection;

/** Defines lookup of holiday status for task deadlines. */
public interface HolidayLookupBoundary {
  /** Resolves holiday status for each supplied deadline. */
  HolidayLookupResult lookup(Country country, Collection<LocalDate> deadlines);
}
