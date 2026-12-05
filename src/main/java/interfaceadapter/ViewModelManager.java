package interfaceadapter;

import java.util.ArrayList;
import java.util.List;

/** Coordinates active-view navigation and cross-view UI notifications. */
public final class ViewModelManager {
  /** Identifies the application screens managed by the navigator. */
  public enum Screen {
    WELCOME,
    LOGIN,
    SIGN_UP,
    BASE,
    CREATE_TASK,
    EDIT_TASK,
    MONITORING
  }

  /** Receives navigation, warning, and busy-state notifications. */
  public interface Listener {
    /** Responds to a change in the active screen. */
    void stateChanged();

    /**
     * Displays a non-blocking warning.
     *
     * @param message warning text
     */
    void warningRaised(String message);

    /**
     * Updates the busy indicator.
     *
     * @param busy whether background work is in progress
     */
    void busyChanged(boolean busy);
  }

  private final List<Listener> listeners = new ArrayList<>();
  private Screen activeView = Screen.WELCOME;

  public Screen getActiveView() {
    return activeView;
  }

  public void setActiveView(Screen view) {
    activeView = view;
  }

  /**
   * Registers a navigation listener.
   *
   * @param listener observer to register
   */
  public void addListener(Listener listener) {
    listeners.add(listener);
  }

  /** Notifies listeners that the active screen changed. */
  public void notifyStateChanged() {
    for (Listener listener : List.copyOf(listeners)) {
      listener.stateChanged();
    }
  }

  /**
   * Notifies listeners of a warning message.
   *
   * @param message warning text
   */
  public void notifyWarning(String message) {
    for (Listener listener : List.copyOf(listeners)) {
      listener.warningRaised(message);
    }
  }

  /**
   * Notifies listeners whether the application is busy.
   *
   * @param busy whether background work is in progress
   */
  public void notifyBusy(boolean busy) {
    for (Listener listener : List.copyOf(listeners)) {
      listener.busyChanged(busy);
    }
  }
}
