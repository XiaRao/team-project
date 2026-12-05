package frameworksdrivers.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import usecase.common.ApiFailure;
import usecase.monitoring.AiCommentApiBoundary;

/** Calls Gemini's content-generation endpoint for monitoring study advice. */
public final class GeminiCommentAdapter implements AiCommentApiBoundary {
  private final JsonHttpClient http;
  private final URI modelsBase;
  private final String key;
  private final String model;

  /** Creates a Gemini adapter with its transport, endpoint, key, and model identifier. */
  public GeminiCommentAdapter(JsonHttpClient http, URI modelsBase, String key, String model) {
    this.http = http;
    this.modelsBase = modelsBase;
    this.key = key;
    this.model = model;
  }

  @Override
  public String generateComment(String prompt) throws ApiFailure {
    if (key == null || key.isEmpty() || model == null || !model.matches("[A-Za-z0-9._-]+")) {
      throw new ApiFailure("Gemini credentials/model are not configured");
    }
    try {
      JsonObject part = new JsonObject();
      part.addProperty("text", prompt);
      JsonArray parts = new JsonArray();
      parts.add(part);
      JsonObject content = new JsonObject();
      content.addProperty("role", "user");
      content.add("parts", parts);
      JsonArray contents = new JsonArray();
      contents.add(content);
      JsonObject body = new JsonObject();
      body.add("contents", contents);
      JsonObject response = http.send(HttpRequest.newBuilder(
          modelsBase.resolve("./" + model + ":generateContent"))
          .timeout(Duration.ofSeconds(30)).header("x-goog-api-key", key)
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build()).getAsJsonObject();
      JsonObject candidate = response.getAsJsonArray("candidates").get(0).getAsJsonObject();
      StringBuilder text = new StringBuilder();
      for (JsonElement value : candidate.getAsJsonObject("content").getAsJsonArray("parts")) {
        JsonObject result = value.getAsJsonObject();
        if (result.has("text") && !(result.has("thought")
            && result.get("thought").getAsBoolean())) {
          text.append(result.get("text").getAsString());
        }
      }
      if (text.toString().trim().isEmpty()) {
        throw new ApiFailure("Gemini returned no comment");
      }
      return text.toString();
    } catch (RuntimeException failure) {
      throw new ApiFailure("Invalid Gemini response", failure);
    }
  }
}
