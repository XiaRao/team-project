package entity;

import java.util.ArrayList;
import java.util.List;

/**
 * Groups student tasks as incomplete or completed based on completion progress.
 *
 * <p>Valid student tasks have integer completion percentages from 0 through 100.
 * Tasks below 100% are incomplete; tasks at 100% are completed.
 *
 * <p>Group membership is determined during construction. Later changes to task
 * progress do not automatically move tasks between groups. The groups contain
 * references to the original task objects rather than copies of those objects.
 */
public class StudentTaskCompletionClassification
    extends Classification<StudentTask, TaskCompletion> {
  /**
   * Classifies the supplied tasks while preserving their relative order within
   * each group. The supplied list is not modified.
   *
   * <p>The supplied tasks are assumed to satisfy StudentTask's validation rules.
   * This constructor groups tasks by completion progress only; it does not
   * filter tasks by owner or deadline.
   *
   * @param tasks the nonnull list of nonnull tasks to classify
   * @throws NullPointerException if tasks is null or contains a null task
   */
  public StudentTaskCompletionClassification(List<StudentTask> tasks) {
    // Initialize an empty group for every TaskCompletion value.
    super(TaskCompletion.class);

    List<StudentTask> incompleteTasks = new ArrayList<>();
    List<StudentTask> completedTasks = new ArrayList<>();
    for (StudentTask task : tasks) {
      if (task.getCompletionProgress() < 100) {
        incompleteTasks.add(task);
      } else {
        completedTasks.add(task);
      }
    }

    // Store separate group lists while retaining the original task references.
    this.setTasks(TaskCompletion.INCOMPLETE, incompleteTasks);
    this.setTasks(TaskCompletion.COMPLETED, completedTasks);
  }
}
