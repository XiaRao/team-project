package usecase.edittask;

/** Carries an updated task and confirmation to the edit-task presenter. */
public final class EditTaskOutputData {
  public final usecase.common.TaskData task;
  public final String confirmation;

  /** Creates successful task-editing output. */
  public EditTaskOutputData(usecase.common.TaskData task, String confirmation) {
    this.task = task;
    this.confirmation = confirmation;
  }
}
