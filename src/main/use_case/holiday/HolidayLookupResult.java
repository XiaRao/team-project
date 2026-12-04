package use_case.holiday;
import java.time.LocalDate;
import java.util.Map;
public final class HolidayLookupResult {
    public final Map<LocalDate, HolidayStatus> statusByDate;
    public final boolean unavailable;
    public HolidayLookupResult(Map<LocalDate, HolidayStatus> statusByDate, boolean unavailable) {
        this.statusByDate = Map.copyOf(statusByDate); this.unavailable = unavailable;
    }
}
