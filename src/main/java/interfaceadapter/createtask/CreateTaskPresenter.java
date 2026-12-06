package interfaceadapter.createtask;

import interfaceadapter.PresenterSupport;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import usecase.common.ErrorOutputData;
import usecase.common.TaskFields;
import usecase.createtask.CreateTaskOutputBoundary;
import usecase.createtask.CreateTaskOutputData;

/** Maps task-creation output into state for the create-task view. */
public final class CreateTaskPresenter extends PresenterSupport
    implements CreateTaskOutputBoundary {
  private final CreateTaskViewModel model;

  /** Creates the task-creation presenter. */
  public CreateTaskPresenter(CreateTaskViewModel model, ViewModelManager navigation,
                             UiDispatcher ui) {
    super(navigation, ui);
    this.model = model;
  }

  @Override
  public void prepareSuccessView(CreateTaskOutputData output) {
    ui.dispatch(() -> publish(
        model, new CreateTaskState(TaskFields.empty(), output.confirmation, null)));
  }

  @Override
  public void prepareFailView(ErrorOutputData error) {
    ui.dispatch(() -> publish(model, model.getState().withError(error)));
  }
}
