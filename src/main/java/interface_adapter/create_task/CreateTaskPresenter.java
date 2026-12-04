package interface_adapter.create_task;
import interface_adapter.*;
import use_case.common.*;
import use_case.create_task.*;
public final class CreateTaskPresenter extends PresenterSupport implements CreateTaskOutputBoundary {
    private final CreateTaskViewModel model;
    public CreateTaskPresenter(CreateTaskViewModel model, ViewModelManager navigation, UiDispatcher ui) {
        super(navigation, ui); this.model = model;
    }
    @Override public void prepareSuccessView(CreateTaskOutputData output) { ui.dispatch(() -> publish(model, new CreateTaskState(TaskFields.empty(), output.confirmation, null))); }
    @Override public void prepareFailView(ErrorOutputData error) { ui.dispatch(() -> publish(model, model.getState().withError(error))); }
}
