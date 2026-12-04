package frameworks_drivers;

import com.google.gson.JsonParser;
import entity.Country;
import frameworks_drivers.api.JsonHttpClient;
import frameworks_drivers.api.NagerDateHolidayAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.ArgumentCaptor;
import use_case.common.ApiFailure;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** The JSON transport is mocked: this suite isolates country/year requests and holiday filtering. */
class NagerDateHolidayAdapterTest {
    final JsonHttpClient http = mock(JsonHttpClient.class);
    final NagerDateHolidayAdapter adapter = new NagerDateHolidayAdapter(http, URI.create("https://example.invalid/api/v4/"));
    void response(String json) throws ApiFailure { when(http.send(any())).thenReturn(JsonParser.parseString(json)); }

    @ParameterizedTest @EnumSource(value = Country.class, names = {"CA", "US", "AX"})
    void requestUsesTheIsoCountryYearPublicEndpointAndTimeout(Country country) throws Exception {
        response("[]"); assertTrue(adapter.fetchCountryHolidays(country, 2030).isEmpty());
        ArgumentCaptor<HttpRequest> sent = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http, times(1)).send(sent.capture());
        HttpRequest request = sent.getValue();
        assertEquals("/api/v4/Holidays/" + country.name() + "/2030", request.uri().getPath());
        assertEquals("GET", request.method()); assertEquals(Duration.ofSeconds(20), request.timeout().orElseThrow());
        assertEquals("application/json", request.headers().firstValue("Accept").orElseThrow());
        assertFalse(request.bodyPublisher().isPresent());
    }

    @Test void onlyNationalPublicDatesAreReturnedAndDuplicateDatesAreDeduplicated() throws Exception {
        response("[{\"date\":\"2030-01-01\",\"countryCode\":\"CA\",\"nationalHoliday\":true,\"holidayTypes\":[\"Bank\",\"Public\"]},"
                + "{\"date\":\"2030-01-01\",\"countryCode\":\"CA\",\"nationalHoliday\":true,\"holidayTypes\":[\"Public\"]},"
                + "{\"date\":\"2030-01-02\",\"countryCode\":\"CA\",\"nationalHoliday\":false,\"holidayTypes\":[\"Public\"]},"
                + "{\"date\":\"2030-01-03\",\"countryCode\":\"CA\",\"nationalHoliday\":true,\"holidayTypes\":[\"Bank\"]}]");
        assertEquals(Set.of(LocalDate.of(2030, 1, 1)), adapter.fetchCountryHolidays(Country.CA, 2030));
    }

    @ParameterizedTest @ValueSource(strings = {"null", "{}", "[null]", "[7]", "[{}]",
            "[{\"date\":\"invalid\"}]",
            "[{\"date\":\"2030-02-30\",\"countryCode\":\"CA\",\"nationalHoliday\":true,\"holidayTypes\":[\"Public\"]}]",
            "[{\"date\":\"2031-01-01\",\"countryCode\":\"CA\",\"nationalHoliday\":true,\"holidayTypes\":[\"Public\"]}]",
            "[{\"date\":\"2030-01-01\",\"countryCode\":\"US\",\"nationalHoliday\":true,\"holidayTypes\":[\"Public\"]}]",
            "[{\"date\":\"2030-01-01\",\"countryCode\":\"CA\",\"holidayTypes\":[\"Public\"]}]",
            "[{\"date\":\"2030-01-01\",\"countryCode\":\"CA\",\"nationalHoliday\":true}]"})
    void invalidOrMismatchedRecordsCannotBeTreatedAsKnownHolidayData(String json) throws Exception {
        response(json);
        ApiFailure failure = assertThrows(ApiFailure.class, () -> adapter.fetchCountryHolidays(Country.CA, 2030));
        assertNotNull(failure.getCause());
    }

    @Test void invalidLaterRecordDoesNotReturnTheValidEarlierDatesAsAPartialSuccess() throws Exception {
        response("[{\"date\":\"2030-01-01\",\"countryCode\":\"CA\",\"nationalHoliday\":true,\"holidayTypes\":[\"Public\"]},{}]");
        assertThrows(ApiFailure.class, () -> adapter.fetchCountryHolidays(Country.CA, 2030));
    }

    @Test void transportFailurePropagatesWithoutBecomingAnEmptyHolidayYear() throws Exception {
        ApiFailure failure = new ApiFailure("offline"); when(http.send(any())).thenThrow(failure);
        assertSame(failure, assertThrows(ApiFailure.class, () -> adapter.fetchCountryHolidays(Country.CA, 2030)));
    }
}
