package usecase.deletetask;

/** Carries deletion confirmation and identifiers to the presenter. */
public final class DeleteTaskOutputData {
  public final int userId;
  public final int taskId;
  public final String confirmation;

  /** Creates successful task-deletion output. */
  public DeleteTaskOutputData(int userId, int taskId, String confirmation) {
    this.userId = userId;
    this.taskId = taskId;
    this.confirmation = confirmation;
  }
}
