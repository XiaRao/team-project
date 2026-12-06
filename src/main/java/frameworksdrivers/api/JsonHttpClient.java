package frameworksdrivers.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import usecase.common.ApiFailure;

/**
 * Transport only: API-specific request/response mapping stays in the two adapters.
 */
public final class JsonHttpClient {
  private final HttpClient client;

  /** Creates a JSON transport backed by the supplied HTTP client. */
  public JsonHttpClient(HttpClient client) {
    this.client = client;
  }

  /** Sends a request and parses its successful JSON response. */
  public JsonElement send(HttpRequest request) throws ApiFailure {
    try {
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) {
        throw new ApiFailure("External service returned HTTP " + response.statusCode());
      }
      return JsonParser.parseString(response.body());
    } catch (InterruptedException failure) {
      Thread.currentThread().interrupt();
      throw new ApiFailure("Request interrupted", failure);
    } catch (IOException | RuntimeException failure) {
      throw new ApiFailure("External request failed", failure);
    }
  }
}
