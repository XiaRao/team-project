package usecase.createtask;

/** Carries task fields from the create controller to the create interactor. */
public final class CreateTaskInputData {
  public final usecase.common.TaskFields fields;

  /** Creates a task-creation request. */
  public CreateTaskInputData(usecase.common.TaskFields fields) {
    this.fields = fields;
  }
}
