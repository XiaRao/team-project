package interfaceadapter.deletetask;

import interfaceadapter.PresenterSupport;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import interfaceadapter.edittask.EditTaskState;
import interfaceadapter.edittask.EditTaskViewModel;
import java.util.List;
import java.util.stream.Collectors;
import usecase.common.ErrorOutputData;
import usecase.common.TaskData;
import usecase.common.TaskFields;
import usecase.deletetask.DeleteTaskOutputBoundary;
import usecase.deletetask.DeleteTaskOutputData;

/** Removes a deleted task from the edit-view state and publishes confirmation. */
public final class DeleteTaskPresenter extends PresenterSupport
    implements DeleteTaskOutputBoundary {
  private final EditTaskViewModel model;

  /** Creates the task-deletion presenter. */
  public DeleteTaskPresenter(EditTaskViewModel model, ViewModelManager navigation,
                             UiDispatcher ui) {
    super(navigation, ui);
    this.model = model;
  }

  @Override
  public void prepareSuccessView(DeleteTaskOutputData output) {
    ui.dispatch(() -> {
      List<TaskData> rows = model.getState().tasks.stream()
          .filter(task -> task.taskId != output.taskId)
          .collect(Collectors.toList());
      publish(model, new EditTaskState(rows, null, TaskFields.empty(), output.confirmation, null));
    });
  }

  @Override
  public void prepareFailView(ErrorOutputData error) {
    ui.dispatch(() -> publish(model, model.getState().withError(error)));
  }
}
