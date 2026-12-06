package interfaceadapter.edittask;

import interfaceadapter.PresenterSupport;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import java.util.ArrayList;
import java.util.List;
import usecase.common.ErrorOutputData;
import usecase.common.TaskData;
import usecase.common.TaskFields;
import usecase.edittask.EditTaskListOutputData;
import usecase.edittask.EditTaskOutputBoundary;
import usecase.edittask.EditTaskOutputData;

/** Maps loaded or updated tasks into state for the edit-task view. */
public final class EditTaskPresenter extends PresenterSupport implements EditTaskOutputBoundary {
  private final EditTaskViewModel model;

  /** Creates the task-editing presenter. */
  public EditTaskPresenter(EditTaskViewModel model, ViewModelManager navigation, UiDispatcher ui) {
    super(navigation, ui);
    this.model = model;
  }

  @Override
  public void prepareTaskList(EditTaskListOutputData output) {
    ui.dispatch(() -> {
      publish(model, new EditTaskState(output.tasks, null, TaskFields.empty(), "", null));
      navigate(ViewModelManager.Screen.EDIT_TASK);
    });
  }

  @Override
  public void prepareSuccessView(EditTaskOutputData output) {
    ui.dispatch(() -> {
      List<TaskData> rows = new ArrayList<>(model.getState().tasks);
      for (int index = 0; index < rows.size(); index++) {
        if (rows.get(index).taskId == output.task.taskId) {
          rows.set(index, output.task);
          break;
        }
      }
      publish(model, new EditTaskState(
          rows, output.task.taskId, output.task.fields(), output.confirmation, null));
    });
  }

  @Override
  public void prepareFailView(ErrorOutputData error) {
    ui.dispatch(() -> publish(model, model.getState().withError(error)));
  }
}
