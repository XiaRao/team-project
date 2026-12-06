package usecase.holiday;

import java.time.LocalDate;
import java.util.Map;

/** Carries holiday statuses and API-availability information to monitoring. */
public final class HolidayLookupResult {
  public final Map<LocalDate, HolidayStatus> statusByDate;
  public final boolean unavailable;

  /** Creates a holiday lookup result. */
  public HolidayLookupResult(Map<LocalDate, HolidayStatus> statusByDate, boolean unavailable) {
    this.statusByDate = Map.copyOf(statusByDate);
    this.unavailable = unavailable;
  }
}
