package frameworksdrivers.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import entity.Country;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import usecase.common.ApiFailure;
import usecase.holiday.HolidayApiBoundary;

/**
 * Nager.Date Community v4: country before year, national Public holidays only.
 */
public final class NagerDateHolidayAdapter implements HolidayApiBoundary {
  private final JsonHttpClient http;
  private final URI base;

  /** Creates an adapter for the configured Nager.Date API base URI. */
  public NagerDateHolidayAdapter(JsonHttpClient http, URI base) {
    this.http = http;
    this.base = base;
  }

  @Override
  public Set<LocalDate> fetchCountryHolidays(Country country, int year) throws ApiFailure {
    try {
      JsonElement response = http.send(HttpRequest.newBuilder(
          base.resolve("Holidays/" + country.name() + "/" + year))
          .timeout(Duration.ofSeconds(20)).header("Accept", "application/json").GET().build());
      if (!response.isJsonArray()) {
        throw new IllegalArgumentException("Expected holiday array");
      }
      Set<LocalDate> dates = new HashSet<>();
      for (JsonElement item : response.getAsJsonArray()) {
        JsonObject holiday = item.getAsJsonObject();
        LocalDate date = LocalDate.parse(holiday.get("date").getAsString());
        if (date.getYear() != year || !country.name().equals(
            holiday.get("countryCode").getAsString())) {
          throw new IllegalArgumentException("Holiday does not match request");
        }
        boolean publicHoliday = false;
        for (JsonElement type : holiday.getAsJsonArray("holidayTypes")) {
          if ("Public".equals(type.getAsString())) {
            publicHoliday = true;
          }
        }
        if (holiday.get("nationalHoliday").getAsBoolean() && publicHoliday) {
          dates.add(date);
        }
      }
      return dates;
    } catch (RuntimeException failure) {
      throw new ApiFailure("Invalid holiday response", failure);
    }
  }
}
