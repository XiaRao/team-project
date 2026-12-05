package usecase.common;

import entity.DifficultyLevel;
import entity.StudentTask;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Parses raw task-form fields and reports all validation failures together. */
public final class TaskInputParser {
  private TaskInputParser() {
  }

  /** Signals task-form validation errors to a use-case interactor. */
  public static final class InvalidInput extends RuntimeException {
    public final ErrorOutputData error;

    private InvalidInput(Map<String, String> errors) {
      error = new ErrorOutputData(errors);
    }
  }

  /** Holds validated task values ready for entity creation or update. */
  public static final class Parsed {
    public final String title;
    public final String description;
    public final LocalDate deadline;
    public final double hours;
    public final byte progress;
    public final DifficultyLevel difficulty;

    private Parsed(TaskFields fields, LocalDate deadline, double hours, int progress,
                   DifficultyLevel difficulty) {
      title = fields.title;
      description = fields.description;
      this.deadline = deadline;
      this.hours = hours;
      this.progress = (byte) progress;
      this.difficulty = difficulty;
    }
  }

  /** Parses and validates raw fields for task creation or editing. */
  public static Parsed parse(TaskFields fields, boolean creation) {
    Map<String, String> errors = new LinkedHashMap<>();
    if (fields == null) {
      errors.put("general", "Task fields are required.");
      throw new InvalidInput(errors);
    }
    if (fields.title == null || fields.title.isEmpty()) {
      errors.put("title", "Title must not be empty.");
    }
    if (fields.description == null) {
      errors.put("description", "Description must not be null.");
    }
    LocalDate deadline = null;
    try {
      deadline = LocalDate.parse(fields.deadline == null ? "" : fields.deadline.trim());
    } catch (RuntimeException ex) {
      errors.put("deadline", "Deadline must be a valid date (YYYY-MM-DD).");
    }
    double hours = StudentTask.DEFAULT_ESTIMATED_HOURS;
    try {
      if (!(creation && omitted(fields.estimatedHours))) {
        hours = Double.parseDouble(fields.estimatedHours.trim());
      }
      if (!Double.isFinite(hours) || hours <= 0) {
        throw new IllegalArgumentException();
      }
    } catch (RuntimeException ex) {
      errors.put("hours", "Estimated hours must be finite and greater than zero.");
    }
    int progress = 0;
    try {
      if (!(creation && omitted(fields.progress))) {
        progress = Integer.parseInt(fields.progress.trim());
      }
      if (progress < 0 || progress > 100) {
        throw new IllegalArgumentException();
      }
    } catch (RuntimeException ex) {
      errors.put("progress", "Progress must be an integer from 0 to 100.");
    }
    DifficultyLevel difficulty = fields.difficulty;
    if (creation && difficulty == null) {
      difficulty = StudentTask.DEFAULT_DIFFICULTY_LEVEL;
    }
    if (difficulty == null) {
      errors.put("difficulty", "Select a difficulty.");
    }
    if (!errors.isEmpty()) {
      throw new InvalidInput(errors);
    }
    if (!StudentTask.inputValidation(fields.title, deadline, hours, (byte) progress)) {
      errors.put("general", "Invalid task information.");
      throw new InvalidInput(errors);
    }
    return new Parsed(fields, deadline, hours, progress, difficulty);
  }

  private static boolean omitted(String value) {
    return value == null || value.trim().isEmpty();
  }
}
