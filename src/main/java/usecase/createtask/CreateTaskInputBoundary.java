package usecase.createtask;

/** Defines the input boundary for creating an academic task. */
public interface CreateTaskInputBoundary {
  /** Executes a task-creation request. */
  void execute(CreateTaskInputData input);
}
