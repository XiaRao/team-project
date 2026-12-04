package frameworks_drivers.api;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import use_case.common.ApiFailure;
import java.io.IOException;
import java.net.http.*;
/** Transport only: API-specific request/response mapping stays in the two adapters. */
public final class JsonHttpClient {
    private final HttpClient client;
    public JsonHttpClient(HttpClient client) { this.client = client; }
    public JsonElement send(HttpRequest request) throws ApiFailure {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new ApiFailure("External service returned HTTP " + response.statusCode());
            return JsonParser.parseString(response.body());
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt(); throw new ApiFailure("Request interrupted", failure);
        } catch (IOException | RuntimeException failure) { throw new ApiFailure("External request failed", failure); }
    }
}
