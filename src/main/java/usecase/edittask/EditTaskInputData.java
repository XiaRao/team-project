package usecase.edittask;

import usecase.common.TaskFields;

/** Carries a task-loading or task-saving request. */
public final class EditTaskInputData {
  /** Identifies whether the use case loads tasks or saves an edited task. */
  public enum Intent {
    LOAD,
    SAVE
  }

  public final Intent intent;
  public final int taskId;
  public final TaskFields fields;

  /** Creates an edit-task request. */
  public EditTaskInputData(Intent intent, int taskId, TaskFields fields) {
    this.intent = intent;
    this.taskId = taskId;
    this.fields = fields;
  }
}
