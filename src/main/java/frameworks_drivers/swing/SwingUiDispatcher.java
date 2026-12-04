package frameworks_drivers.swing;
import interface_adapter.UiDispatcher;
import javax.swing.SwingUtilities;
import java.lang.reflect.InvocationTargetException;
public final class SwingUiDispatcher implements UiDispatcher {
    @Override public void dispatch(Runnable publication) {
        if (SwingUtilities.isEventDispatchThread()) { publication.run(); return; }
        try { SwingUtilities.invokeAndWait(publication); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new IllegalStateException(failure); }
        catch (InvocationTargetException failure) { throw new IllegalStateException(failure.getCause()); }
    }
}
