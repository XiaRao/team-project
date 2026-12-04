package use_case.holiday;
import entity.Country;
import java.time.LocalDate;
import java.util.Collection;
public interface HolidayLookupBoundary { HolidayLookupResult lookup(Country country, Collection<LocalDate> deadlines); }
