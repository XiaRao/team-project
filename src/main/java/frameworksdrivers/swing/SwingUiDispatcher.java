package frameworksdrivers.swing;

import interfaceadapter.UiDispatcher;
import java.lang.reflect.InvocationTargetException;
import javax.swing.SwingUtilities;

/** Dispatches UI publications synchronously on Swing's event-dispatch thread. */
public final class SwingUiDispatcher implements UiDispatcher {
  @Override
  public void dispatch(Runnable publication) {
    if (SwingUtilities.isEventDispatchThread()) {
      publication.run();
      return;
    }
    try {
      SwingUtilities.invokeAndWait(publication);
    } catch (InterruptedException failure) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(failure);
    } catch (InvocationTargetException failure) {
      throw new IllegalStateException(failure.getCause());
    }
  }
}
