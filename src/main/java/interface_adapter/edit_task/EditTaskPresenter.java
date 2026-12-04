package interface_adapter.edit_task;
import interface_adapter.*;
import use_case.common.*;
import use_case.edit_task.*;
import java.util.ArrayList;
import java.util.List;
public final class EditTaskPresenter extends PresenterSupport implements EditTaskOutputBoundary {
    private final EditTaskViewModel model;
    public EditTaskPresenter(EditTaskViewModel model, ViewModelManager navigation, UiDispatcher ui) { super(navigation, ui); this.model = model; }
    @Override public void prepareTaskList(EditTaskListOutputData output) {
        ui.dispatch(() -> {
            publish(model, new EditTaskState(output.tasks, null, TaskFields.empty(), "", null));
            navigate(ViewModelManager.Screen.EDIT_TASK);
        });
    }
    @Override public void prepareSuccessView(EditTaskOutputData output) {
        ui.dispatch(() -> {
            List<TaskData> rows = new ArrayList<>(model.getState().tasks);
            for (int index = 0; index < rows.size(); index++) if (rows.get(index).taskId == output.task.taskId) { rows.set(index, output.task); break; }
            publish(model, new EditTaskState(rows, output.task.taskId, output.task.fields(), output.confirmation, null));
        });
    }
    @Override public void prepareFailView(ErrorOutputData error) { ui.dispatch(() -> publish(model, model.getState().withError(error))); }
}
