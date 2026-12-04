package interface_adapter;
import java.util.ArrayList;
import java.util.List;
/** State access/publication occurs on the UI thread; listeners reference interfaces, never Views. */
public class ViewModel<S> {
    private S state;
    private final List<ViewModelListener> listeners = new ArrayList<>();
    public ViewModel(S state) { this.state = state; }
    public S getState() { return state; }
    public void setState(S state) { this.state = state; }
    public void addListener(ViewModelListener listener) { listeners.add(listener); }
    public void notifyStateChanged() { for (ViewModelListener listener : List.copyOf(listeners)) listener.stateChanged(); }
}
