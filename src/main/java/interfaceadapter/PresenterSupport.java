package interfaceadapter;

import usecase.common.ErrorOutputData;
import usecase.common.FailureOutputBoundary;
import usecase.common.StorageFailureOutputData;

/** Shares state-publication and navigation behaviour between presenters. */
public abstract class PresenterSupport implements FailureOutputBoundary {
  protected final ViewModelManager navigation;
  protected final UiDispatcher ui;

  /**
   * Creates shared presenter support.
   *
   * @param navigation coordinator for screen changes
   * @param ui dispatcher for UI-thread publications
   */
  protected PresenterSupport(ViewModelManager navigation, UiDispatcher ui) {
    this.navigation = navigation;
    this.ui = ui;
  }

  /**
   * Publishes a new state through a view model.
   *
   * @param model target view model
   * @param state state to publish
   * @param <S> state type
   */
  protected <S> void publish(ViewModel<S> model, S state) {
    model.setState(state);
    model.notifyStateChanged();
  }

  /**
   * Activates a screen after a successful presentation.
   *
   * @param screen screen to display
   */
  protected void navigate(ViewModelManager.Screen screen) {
    navigation.setActiveView(screen);
    navigation.notifyStateChanged();
  }

  @Override
  public void prepareStorageFailure(StorageFailureOutputData failure) {
    ui.dispatch(() -> navigation.notifyWarning(failure.message()));
  }

  @Override
  public void prepareFailView(ErrorOutputData error) {
    ui.dispatch(() -> navigation.notifyWarning(error.message()));
  }
}
