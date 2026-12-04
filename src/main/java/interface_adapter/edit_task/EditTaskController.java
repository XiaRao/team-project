package interface_adapter.edit_task;
import interface_adapter.ActionExecutor;
import use_case.edit_task.*;
public final class EditTaskController {
    private final EditTaskInputBoundary input;
    private final ActionExecutor actions;
    public EditTaskController(EditTaskInputBoundary input, ActionExecutor actions) { this.input = input; this.actions = actions; }
    public void load() {
        EditTaskInputData data = new EditTaskInputData(EditTaskInputData.Intent.LOAD, 0, null);
        actions.execute(() -> input.execute(data));
    }
    public void save(int taskId, use_case.common.TaskFields fields) {
        EditTaskInputData data = new EditTaskInputData(EditTaskInputData.Intent.SAVE, taskId, fields);
        actions.execute(() -> input.execute(data));
    }
}
