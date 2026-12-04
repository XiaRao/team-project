package interface_adapter;
import use_case.common.*;
public abstract class PresenterSupport implements FailureOutputBoundary {
    protected final ViewModelManager navigation;
    protected final UiDispatcher ui;
    protected PresenterSupport(ViewModelManager navigation, UiDispatcher ui) { this.navigation = navigation; this.ui = ui; }
    protected <S> void publish(ViewModel<S> model, S state) { model.setState(state); model.notifyStateChanged(); }
    protected void navigate(ViewModelManager.Screen screen) { navigation.setActiveView(screen); navigation.notifyStateChanged(); }
    @Override public void prepareStorageFailure(StorageFailureOutputData failure) {
        ui.dispatch(() -> navigation.notifyWarning(failure.message()));
    }
    @Override public void prepareFailView(ErrorOutputData error) { ui.dispatch(() -> navigation.notifyWarning(error.message())); }
}
