package interface_adapter.delete_task;
import interface_adapter.ActionExecutor;
import use_case.delete_task.*;
public final class DeleteTaskController {
    private final DeleteTaskInputBoundary input;
    private final ActionExecutor actions;
    public DeleteTaskController(DeleteTaskInputBoundary input, ActionExecutor actions) { this.input = input; this.actions = actions; }
    public void delete(int taskId) {
        DeleteTaskInputData data = new DeleteTaskInputData(taskId);
        actions.execute(() -> input.execute(data));
    }
}
