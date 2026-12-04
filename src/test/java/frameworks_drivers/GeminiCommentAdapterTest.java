package frameworks_drivers;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import frameworks_drivers.api.GeminiCommentAdapter;
import frameworks_drivers.api.JsonHttpClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.ArgumentCaptor;
import use_case.common.ApiFailure;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** The JSON transport is mocked: this suite isolates Gemini request/response mapping. */
class GeminiCommentAdapterTest {
    final JsonHttpClient http = mock(JsonHttpClient.class);
    GeminiCommentAdapter adapter(String key, String model) {
        return new GeminiCommentAdapter(http, URI.create("https://example.invalid/v1beta/models/"), key, model);
    }
    void response(String json) throws ApiFailure { when(http.send(any())).thenReturn(JsonParser.parseString(json)); }

    @ParameterizedTest @ValueSource(strings = {"test-model", "model_1", "model.2"})
    void requestUsesTheConfiguredModelHeaderCredentialsTimeoutAndEscapedUserContent(String model) throws Exception {
        response("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Advice\"}]}}]}");
        String prompt = "Title: \"quoted\"\nDescription:\t\\backslash \u00c5land";
        assertEquals("Advice", adapter("private-key", model).generateComment(prompt));
        ArgumentCaptor<HttpRequest> sent = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http, times(1)).send(sent.capture());
        HttpRequest request = sent.getValue();
        assertEquals("/v1beta/models/" + model + ":generateContent", request.uri().getPath());
        assertNull(request.uri().getQuery()); assertEquals("POST", request.method());
        assertEquals(Duration.ofSeconds(30), request.timeout().orElseThrow());
        assertEquals("private-key", request.headers().firstValue("x-goog-api-key").orElseThrow());
        assertEquals("application/json", request.headers().firstValue("Content-Type").orElseThrow());
        JsonObject content = JsonParser.parseString(HttpTestSupport.body(request)).getAsJsonObject()
                .getAsJsonArray("contents").get(0).getAsJsonObject();
        assertEquals("user", content.get("role").getAsString());
        assertEquals(prompt, content.getAsJsonArray("parts").get(0).getAsJsonObject().get("text").getAsString());
    }

    static Stream<Arguments> invalidConfiguration() {
        return Stream.of(Arguments.of(null, "model"), Arguments.of("", "model"), Arguments.of("key", null),
                Arguments.of("key", ""), Arguments.of("key", "../escape"), Arguments.of("key", "model/name"),
                Arguments.of("key", "model?key=value"), Arguments.of("key", "model name"));
    }
    @ParameterizedTest @MethodSource("invalidConfiguration")
    void invalidConfigurationFailsBeforeCallingTheTransport(String key, String model) {
        assertThrows(ApiFailure.class, () -> adapter(key, model).generateComment("Prompt"));
        verifyNoInteractions(http);
    }

    @Test void responseJoinsOnlyVisibleTextPartsAndPreservesTheirWhitespace() throws Exception {
        response("{\"candidates\":[{\"content\":{\"parts\":["
                + "{\"text\":\"hidden\",\"thought\":true},{\"text\":\" Study \"},"
                + "{\"functionCall\":{}},{\"text\":\"today \",\"thought\":false}]}}]}");
        assertEquals(" Study today ", adapter("key", "model").generateComment("Prompt"));
    }

    @Test void responseUsesTheFirstCandidateWithoutMixingAlternativeAnswers() throws Exception {
        response("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"First\"}]}},"
                + "{\"content\":{\"parts\":[{\"text\":\"Alternative\"}]}}]}");
        assertEquals("First", adapter("key", "model").generateComment("Prompt"));
    }

    @ParameterizedTest @ValueSource(strings = {"null", "[]", "{}", "{\"candidates\":[]}",
            "{\"candidates\":[{}]}", "{\"candidates\":[{\"content\":{}}]}",
            "{\"candidates\":[{\"content\":{\"parts\":[]}}]}",
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\" \\n\\t\"}]}}]}",
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"hidden\",\"thought\":true}]}}]}",
            "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}"})
    void malformedBlockedOrEmptyResponsesAreApiFailures(String json) throws Exception {
        response(json);
        assertThrows(ApiFailure.class, () -> adapter("key", "model").generateComment("Prompt"));
    }

    @Test void transportFailurePropagatesAsTheSameApiFailure() throws Exception {
        ApiFailure failure = new ApiFailure("offline");
        when(http.send(any())).thenThrow(failure);
        assertSame(failure, assertThrows(ApiFailure.class, () -> adapter("key", "model").generateComment("Prompt")));
    }
}
