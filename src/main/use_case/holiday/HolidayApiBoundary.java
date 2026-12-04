package use_case.holiday;
import use_case.common.ApiFailure;
import entity.Country;
import java.time.LocalDate;
import java.util.Set;
public interface HolidayApiBoundary { Set<LocalDate> fetchCountryHolidays(Country country, int year) throws ApiFailure; }
