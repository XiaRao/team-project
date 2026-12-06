package interfaceadapter.deletetask;

import interfaceadapter.ActionExecutor;
import usecase.deletetask.DeleteTaskInputBoundary;
import usecase.deletetask.DeleteTaskInputData;

/** Converts a delete request into the delete-task use case. */
public final class DeleteTaskController {
  private final DeleteTaskInputBoundary input;
  private final ActionExecutor actions;

  /**
   * Creates a controller for task deletion.
   *
   * @param input delete-task use-case boundary
   * @param actions executor for use-case work
   */
  public DeleteTaskController(DeleteTaskInputBoundary input, ActionExecutor actions) {
    this.input = input;
    this.actions = actions;
  }

  /**
   * Requests deletion of a task.
   *
   * @param taskId identifier of the task to remove
   */
  public void delete(int taskId) {
    DeleteTaskInputData data = new DeleteTaskInputData(taskId);
    actions.execute(() -> input.execute(data));
  }
}
