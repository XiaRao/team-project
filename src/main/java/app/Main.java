package app;

import frameworksdrivers.api.GeminiCommentAdapter;
import frameworksdrivers.api.JsonHttpClient;
import frameworksdrivers.api.NagerDateHolidayAdapter;
import frameworksdrivers.persistence.SqliteDatabase;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import usecase.common.StorageFailure;
import usecase.common.StorageFailureOutputData;

/**
 * Startup only. Runtime actions are handled by the injected components.
 */
public final class Main {
  private Main() {
  }

  /** Starts the application after initializing local storage and API adapters. */
  public static void main(String[] args) {
    try {
      String configured = System.getenv("PLANNER_DATABASE");
      Path path = configured == null || configured.isEmpty()
          ? Paths.get(".student-task-planner", "planner.db") : Paths.get(configured);
      Path parent = path.toAbsolutePath().getParent();
      try {
        if (parent != null) {
          Files.createDirectories(parent);
        }
      } catch (IOException failure) {
        throw new StorageFailure(StorageFailure.Operation.WRITE, failure);
      }
      SqliteDatabase database = new SqliteDatabase("jdbc:sqlite:" + path.toAbsolutePath());
      database.initialize();
      JsonHttpClient http = new JsonHttpClient(HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5)).build());
      String template;
      try (InputStream stream = Main.class.getResourceAsStream("/monitoring-prompt.md")) {
        if (stream == null) {
          throw new IOException("Missing monitoring prompt");
        }
        template = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
      }
      AppBuilder builder = new AppBuilder(database)
          .withHolidayApi(new NagerDateHolidayAdapter(
              http, URI.create("https://nagerholidays.com/api/v4/")))
          .withAiApi(new GeminiCommentAdapter(
              http, URI.create("https://generativelanguage.googleapis.com/v1beta/models/"),
              System.getenv("GEMINI_API_KEY"), System.getenv("GEMINI_MODEL")))
          .withPromptTemplate(template);
      SwingUtilities.invokeLater(() -> builder.build().show());
    } catch (StorageFailure failure) {
      startupWarning(new StorageFailureOutputData(failure.operation).message());
    } catch (IOException failure) {
      startupWarning(new StorageFailureOutputData(StorageFailure.Operation.READ).message());
    }
  }

  private static void startupWarning(String message) {
    if (GraphicsEnvironment.isHeadless()) {
      System.err.println(message);
    } else {
      SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
          null, message, "Student Task Planner", JOptionPane.WARNING_MESSAGE));
    }
  }
}
