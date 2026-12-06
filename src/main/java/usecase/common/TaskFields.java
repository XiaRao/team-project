package usecase.common;

import entity.DifficultyLevel;

/**
 * Raw form values, copied for one execution. No entity or UI component references.
 */
public final class TaskFields {
  public final String title;
  public final String description;
  public final String deadline;
  public final String estimatedHours;
  public final String progress;
  public final DifficultyLevel difficulty;

  /** Creates raw fields collected from a task form. */
  public TaskFields(String title, String description, String deadline, String estimatedHours,
                    String progress, DifficultyLevel difficulty) {
    this.title = title;
    this.description = description;
    this.deadline = deadline;
    this.estimatedHours = estimatedHours;
    this.progress = progress;
    this.difficulty = difficulty;
  }

  /** Returns empty form fields for a new draft. */
  public static TaskFields empty() {
    return new TaskFields("", "", "", "", "", null);
  }

  /** Returns these fields with replacement completion-progress text. */
  public TaskFields withProgress(String value) {
    return new TaskFields(title, description, deadline, estimatedHours, value, difficulty);
  }
}
