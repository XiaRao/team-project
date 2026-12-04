package frameworks_drivers.swing;
import interface_adapter.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
/** One queue serializes storage, sessions and Entity factory operations outside the EDT. */
public final class SerialActionExecutor implements ActionExecutor, AutoCloseable {
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> new Thread(r, "planner-actions"));
    private final ViewModelManager navigation;
    private final UiDispatcher ui;
    private final AtomicInteger pending = new AtomicInteger();
    public SerialActionExecutor(ViewModelManager navigation, UiDispatcher ui) { this.navigation = navigation; this.ui = ui; }
    @Override public void execute(Runnable action) {
        if (pending.getAndIncrement() == 0) ui.dispatch(() -> navigation.notifyBusy(true));
        try {
            worker.execute(() -> {
                try { action.run(); }
                catch (RuntimeException failure) { ui.dispatch(() -> navigation.notifyWarning("Unable to complete the action.")); }
                finally { completed(); }
            });
        } catch (RejectedExecutionException failure) { completed(); throw failure; }
    }
    private void completed() {
        if (pending.decrementAndGet() == 0) ui.dispatch(() -> {
            if (pending.get() == 0) navigation.notifyBusy(false);
        });
    }
    @Override public void close() { worker.shutdown(); }
}
