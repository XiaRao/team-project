package interface_adapter;
import java.util.ArrayList;
import java.util.List;
public final class ViewModelManager {
    public enum Screen { WELCOME, LOGIN, SIGN_UP, BASE, CREATE_TASK, EDIT_TASK, MONITORING }
    public interface Listener {
        void stateChanged();
        void warningRaised(String message);
        void busyChanged(boolean busy);
    }
    private final List<Listener> listeners = new ArrayList<>();
    private Screen activeView = Screen.WELCOME;
    public Screen getActiveView() { return activeView; }
    public void setActiveView(Screen view) { activeView = view; }
    public void addListener(Listener listener) { listeners.add(listener); }
    public void notifyStateChanged() { for (Listener listener : List.copyOf(listeners)) listener.stateChanged(); }
    public void notifyWarning(String message) { for (Listener listener : List.copyOf(listeners)) listener.warningRaised(message); }
    public void notifyBusy(boolean busy) { for (Listener listener : List.copyOf(listeners)) listener.busyChanged(busy); }
}
