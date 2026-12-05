package interfaceadapter;

import java.util.ArrayList;
import java.util.List;

/**
 * State access/publication occurs on the UI thread; listeners reference interfaces, never Views.
 */
public class ViewModel<S> {
  private S state;
  private final List<ViewModelListener> listeners = new ArrayList<>();

  /**
   * Creates a view model with its initial state.
   *
   * @param state initial state to expose
   */
  public ViewModel(S state) {
    this.state = state;
  }

  public S getState() {
    return state;
  }

  public void setState(S state) {
    this.state = state;
  }

  /**
   * Registers a listener for future state publications.
   *
   * @param listener observer to register
   */
  public void addListener(ViewModelListener listener) {
    listeners.add(listener);
  }

  /** Notifies registered observers that this model's state changed. */
  public void notifyStateChanged() {
    for (ViewModelListener listener : List.copyOf(listeners)) {
      listener.stateChanged();
    }
  }
}
