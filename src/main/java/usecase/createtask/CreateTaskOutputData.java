package usecase.createtask;

/** Carries the persisted task and confirmation to the create-task presenter. */
public final class CreateTaskOutputData {
  public final usecase.common.TaskData task;
  public final String confirmation;

  /** Creates successful task-creation output. */
  public CreateTaskOutputData(usecase.common.TaskData task, String confirmation) {
    this.task = task;
    this.confirmation = confirmation;
  }
}
