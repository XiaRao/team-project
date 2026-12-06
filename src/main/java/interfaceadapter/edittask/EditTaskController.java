package interfaceadapter.edittask;

import interfaceadapter.ActionExecutor;
import usecase.edittask.EditTaskInputBoundary;
import usecase.edittask.EditTaskInputData;

/** Converts edit-screen actions into edit-task use-case requests. */
public final class EditTaskController {
  private final EditTaskInputBoundary input;
  private final ActionExecutor actions;

  /**
   * Creates a controller for task editing.
   *
   * @param input edit-task use-case boundary
   * @param actions executor for use-case work
   */
  public EditTaskController(EditTaskInputBoundary input, ActionExecutor actions) {
    this.input = input;
    this.actions = actions;
  }

  /** Requests the current user's editable task list. */
  public void load() {
    EditTaskInputData data = new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null);
    actions.execute(() -> input.execute(data));
  }

  /**
   * Requests an update to a task.
   *
   * @param taskId identifier of the task to update
   * @param fields replacement task fields
   */
  public void save(int taskId, usecase.common.TaskFields fields) {
    EditTaskInputData data = new EditTaskInputData(EditTaskInputData.Intent.SAVE, taskId, fields);
    actions.execute(() -> input.execute(data));
  }
}
