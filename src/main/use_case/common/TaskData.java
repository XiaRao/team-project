package use_case.common;
import entity.DifficultyLevel;
import entity.StudentTask;
import java.time.LocalDate;
/** Immutable snapshot; live entities never cross the output boundary. */
public final class TaskData {
    public final int taskId, userId, progress;
    public final String title, description;
    public final LocalDate deadline;
    public final double estimatedHours;
    public final DifficultyLevel difficulty;
    private TaskData(StudentTask task) {
        taskId = task.getUniqueTaskId(); userId = task.getUniqueUserId();
        title = task.getTitle(); description = task.getDescription(); deadline = task.getDeadline();
        estimatedHours = task.getEstimatedHoursToCompleteTask(); progress = task.getCompletionProgress();
        difficulty = task.getDifficultyLevel();
    }
    public static TaskData from(StudentTask task) { return new TaskData(task); }
    public TaskFields fields() {
        return new TaskFields(title, description, deadline.toString(), Double.toString(estimatedHours),
                              Integer.toString(progress), difficulty);
    }
    @Override public String toString() { return title + " (" + deadline + ", " + progress + "%)"; }
}
