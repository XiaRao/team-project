package frameworks_drivers;

import com.google.gson.JsonElement;
import frameworks_drivers.api.JsonHttpClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.ApiFailure;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JsonHttpClientTest {
    final HttpClient transport = mock(HttpClient.class);
    @SuppressWarnings("unchecked") final HttpResponse<String> response = mock(HttpResponse.class);
    final HttpRequest request = HttpRequest.newBuilder(URI.create("https://example.invalid/data")).GET().build();
    final JsonHttpClient client = new JsonHttpClient(transport);

    @BeforeEach void configureTransport() throws Exception {
        when(transport.send(same(request), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(response);
        when(response.statusCode()).thenReturn(200);
    }

    @ParameterizedTest @ValueSource(strings = {"{\"value\":7}", "[1,2]", "null"})
    void successfulResponsesAreParsedAndTheOriginalRequestIsForwarded(String json) throws Exception {
        when(response.body()).thenReturn(json);
        JsonElement actual = client.send(request);
        assertEquals(com.google.gson.JsonParser.parseString(json), actual);
        verify(transport, times(1)).send(same(request), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any());
    }

    @ParameterizedTest @ValueSource(ints = {201, 204, 301, 400, 401, 429, 500, 503})
    void nonSuccessStatusesAreFailuresEvenWhenTheirBodyIsValidJson(int status) {
        when(response.statusCode()).thenReturn(status);
        ApiFailure failure = assertThrows(ApiFailure.class, () -> client.send(request));
        assertEquals("External service returned HTTP " + status, failure.getMessage());
        verify(response, never()).body();
    }

    @ParameterizedTest @NullSource @ValueSource(strings = {"{", "[}", "{\"unfinished\":"})
    void malformedOrMissingBodiesAreReportedAsApiFailures(String body) {
        when(response.body()).thenReturn(body);
        ApiFailure failure = assertThrows(ApiFailure.class, () -> client.send(request));
        assertNotNull(failure.getCause());
    }

    @Test void transportIoFailureRetainsItsCause() throws Exception {
        IOException cause = new IOException("offline");
        when(transport.send(any(), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenThrow(cause);
        assertSame(cause, assertThrows(ApiFailure.class, () -> client.send(request)).getCause());
    }

    @Test void transportRuntimeFailureIsAlsoMappedToApiFailure() throws Exception {
        IllegalStateException cause = new IllegalStateException("transport unavailable");
        when(transport.send(any(), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenThrow(cause);
        assertSame(cause, assertThrows(ApiFailure.class, () -> client.send(request)).getCause());
    }

    @Test void interruptionRestoresTheFlagAndRetainsItsCause() throws Exception {
        assertFalse(Thread.currentThread().isInterrupted());
        InterruptedException cause = new InterruptedException("cancelled");
        when(transport.send(any(), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenThrow(cause);
        try {
            ApiFailure failure = assertThrows(ApiFailure.class, () -> client.send(request));
            assertSame(cause, failure.getCause());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }
}
