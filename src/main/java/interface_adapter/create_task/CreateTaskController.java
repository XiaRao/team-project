package interface_adapter.create_task;
import interface_adapter.ActionExecutor;
import use_case.create_task.*;
public final class CreateTaskController {
    private final CreateTaskInputBoundary input;
    private final ActionExecutor actions;
    public CreateTaskController(CreateTaskInputBoundary input, ActionExecutor actions) { this.input = input; this.actions = actions; }
    public void create(use_case.common.TaskFields fields) {
        CreateTaskInputData data = new CreateTaskInputData(fields);
        actions.execute(() -> input.execute(data));
    }
}
