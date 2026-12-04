package use_case.common;
import entity.DifficultyLevel;
/** Raw form values, copied for one execution. No entity or UI component references. */
public final class TaskFields {
    public final String title, description, deadline, estimatedHours, progress;
    public final DifficultyLevel difficulty;
    public TaskFields(String title, String description, String deadline, String estimatedHours,
                      String progress, DifficultyLevel difficulty) {
        this.title = title; this.description = description; this.deadline = deadline;
        this.estimatedHours = estimatedHours; this.progress = progress; this.difficulty = difficulty;
    }
    public static TaskFields empty() { return new TaskFields("", "", "", "", "", null); }
    public TaskFields withProgress(String value) {
        return new TaskFields(title, description, deadline, estimatedHours, value, difficulty);
    }
}
