package usecase.edittask;

/** Defines the input boundary for loading and editing tasks. */
public interface EditTaskInputBoundary {
  /** Executes a task-editing request. */
  void execute(EditTaskInputData input);
}
