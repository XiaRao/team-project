package integration_tests.headless_swing;

import frameworksdrivers.swing.SwingUiDispatcher;
import interfaceadapter.ViewModelManager;
import interfaceadapter.createtask.CreateTaskPresenter;
import interfaceadapter.createtask.CreateTaskViewModel;
import org.junit.jupiter.api.Test;
import usecase.common.ErrorOutputData;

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
