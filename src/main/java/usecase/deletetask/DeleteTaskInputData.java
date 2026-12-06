package usecase.deletetask;

/** Carries the identifier of a task requested for deletion. */
public final class DeleteTaskInputData {
  public final int taskId;

  /** Creates a task-deletion request. */
  public DeleteTaskInputData(int taskId) {
    this.taskId = taskId;
  }
}
