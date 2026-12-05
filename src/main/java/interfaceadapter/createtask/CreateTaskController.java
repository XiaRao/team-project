package interfaceadapter.createtask;

import interfaceadapter.ActionExecutor;
import usecase.createtask.CreateTaskInputBoundary;
import usecase.createtask.CreateTaskInputData;

/** Converts create-screen actions into create-task use-case requests. */
public final class CreateTaskController {
  private final CreateTaskInputBoundary input;
  private final ActionExecutor actions;

  /**
   * Creates a controller for task creation.
   *
   * @param input create-task use-case boundary
   * @param actions executor for use-case work
   */
  public CreateTaskController(CreateTaskInputBoundary input, ActionExecutor actions) {
    this.input = input;
    this.actions = actions;
  }

  /**
   * Requests creation of a task from form fields.
   *
   * @param fields task fields entered by the user
   */
  public void create(usecase.common.TaskFields fields) {
    CreateTaskInputData data = new CreateTaskInputData(fields);
    actions.execute(() -> input.execute(data));
  }
}
