package usecase.holiday;

import entity.Country;
import java.time.LocalDate;
import java.util.Set;
import usecase.common.ApiFailure;

/** Defines the external public-holiday API used by monitoring. */
public interface HolidayApiBoundary {
  /** Retrieves public-holiday dates for a country and calendar year. */
  Set<LocalDate> fetchCountryHolidays(Country country, int year) throws ApiFailure;
}
