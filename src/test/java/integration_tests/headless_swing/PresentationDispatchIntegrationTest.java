package integration_tests.headless_swing;

import frameworks_drivers.swing.SwingUiDispatcher;
import interface_adapter.ViewModelManager;
import interface_adapter.create_task.CreateTaskPresenter;
import interface_adapter.create_task.CreateTaskViewModel;
import org.junit.jupiter.api.Test;
import use_case.common.ErrorOutputData;

import javax.swing.SwingUtilities;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises a presenter with the real Swing dispatcher and EDT. */
class PresentationDispatchIntegrationTest {
    @Test void presenterPublicationFromWorkerRunsObserversOnTheEdt() {
        CreateTaskViewModel model = new CreateTaskViewModel();
        AtomicBoolean observed = new AtomicBoolean();
        model.addListener(() -> {
            assertTrue(SwingUtilities.isEventDispatchThread());
            observed.set(true);
        });
        new CreateTaskPresenter(model, new ViewModelManager(), new SwingUiDispatcher())
                .prepareFailView(new ErrorOutputData("Invalid"));
        assertTrue(observed.get());
    }
}
