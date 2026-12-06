package frameworksdrivers.swing;

import interfaceadapter.ActionExecutor;
import interfaceadapter.UiDispatcher;
import interfaceadapter.ViewModelManager;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One queue serializes storage, sessions and Entity factory operations outside the EDT.
 */
public final class SerialActionExecutor implements ActionExecutor, AutoCloseable {
  private final ExecutorService worker = Executors.newSingleThreadExecutor(
      r -> new Thread(r, "planner-actions"));
  private final ViewModelManager navigation;
  private final UiDispatcher ui;
  private final AtomicInteger pending = new AtomicInteger();

  /** Creates the single-worker executor and its busy-state collaborators. */
  public SerialActionExecutor(ViewModelManager navigation, UiDispatcher ui) {
    this.navigation = navigation;
    this.ui = ui;
  }

  @Override
  public void execute(Runnable action) {
    if (pending.getAndIncrement() == 0) {
      ui.dispatch(() -> navigation.notifyBusy(true));
    }
    try {
      worker.execute(() -> {
        try {
          action.run();
        } catch (RuntimeException failure) {
          ui.dispatch(() -> navigation.notifyWarning("Unable to complete the action."));
        } finally {
          completed();
        }
      });
    } catch (RejectedExecutionException failure) {
      completed();
      throw failure;
    }
  }

  private void completed() {
    if (pending.decrementAndGet() == 0) {
      ui.dispatch(() -> {
        if (pending.get() == 0) {
          navigation.notifyBusy(false);
        }
      });
    }
  }

  @Override
  public void close() {
    worker.shutdown();
  }
}
