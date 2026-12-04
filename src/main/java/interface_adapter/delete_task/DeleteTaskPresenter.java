package interface_adapter.delete_task;
import interface_adapter.*;
import interface_adapter.edit_task.*;
import use_case.common.*;
import use_case.delete_task.*;
import java.util.List;
import java.util.stream.Collectors;
public final class DeleteTaskPresenter extends PresenterSupport implements DeleteTaskOutputBoundary {
    private final EditTaskViewModel model;
    public DeleteTaskPresenter(EditTaskViewModel model, ViewModelManager navigation, UiDispatcher ui) { super(navigation, ui); this.model = model; }
    @Override public void prepareSuccessView(DeleteTaskOutputData output) {
        ui.dispatch(() -> {
            List<TaskData> rows = model.getState().tasks.stream().filter(task -> task.taskId != output.taskId).collect(Collectors.toList());
            publish(model, new EditTaskState(rows, null, TaskFields.empty(), output.confirmation, null));
        });
    }
    @Override public void prepareFailView(ErrorOutputData error) { ui.dispatch(() -> publish(model, model.getState().withError(error))); }
}
