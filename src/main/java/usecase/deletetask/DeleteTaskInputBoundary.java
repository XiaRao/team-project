package usecase.deletetask;

/** Defines the input boundary for deleting an academic task. */
public interface DeleteTaskInputBoundary {
  /** Executes a task-deletion request. */
  void execute(DeleteTaskInputData input);
}
