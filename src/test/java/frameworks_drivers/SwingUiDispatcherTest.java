package frameworks_drivers;

import frameworks_drivers.swing.SwingUiDispatcher;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import javax.swing.SwingUtilities;
import java.lang.reflect.InvocationTargetException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Swing scheduling is mocked; real EDT collaboration remains in integration_tests/headless_swing. */
class SwingUiDispatcherTest {
    @Test void dispatchOnEdtRunsImmediatelyWithoutSchedulingAnotherCall() {
        Runnable publication = mock(Runnable.class);
        try (MockedStatic<SwingUtilities> swing = mockStatic(SwingUtilities.class)) {
            swing.when(SwingUtilities::isEventDispatchThread).thenReturn(true);
            new SwingUiDispatcher().dispatch(publication);
            verify(publication, times(1)).run();
            swing.verify(SwingUtilities::isEventDispatchThread);
            swing.verifyNoMoreInteractions();
        }
    }

    @Test void dispatchOffEdtUsesInvokeAndWaitAndTheSamePublication() throws Exception {
        Runnable publication = mock(Runnable.class);
        try (MockedStatic<SwingUtilities> swing = mockStatic(SwingUtilities.class)) {
            swing.when(() -> SwingUtilities.invokeAndWait(publication)).thenAnswer(call -> {
                publication.run(); return null;
            });
            new SwingUiDispatcher().dispatch(publication);
            swing.verify(() -> SwingUtilities.invokeAndWait(publication), times(1));
            verify(publication, times(1)).run();
        }
    }

    @Test void failedScheduledPublicationUnwrapsItsOriginalCause() throws Exception {
        Runnable publication = mock(Runnable.class);
        RuntimeException cause = new RuntimeException("rendering failed");
        try (MockedStatic<SwingUtilities> swing = mockStatic(SwingUtilities.class)) {
            swing.when(() -> SwingUtilities.invokeAndWait(publication)).thenThrow(new InvocationTargetException(cause));
            assertSame(cause, assertThrows(IllegalStateException.class,
                    () -> new SwingUiDispatcher().dispatch(publication)).getCause());
            verifyNoInteractions(publication);
        }
    }

    @Test void interruptedSchedulingRestoresTheThreadFlag() throws Exception {
        Runnable publication = mock(Runnable.class);
        InterruptedException cause = new InterruptedException("cancelled");
        try (MockedStatic<SwingUtilities> swing = mockStatic(SwingUtilities.class)) {
            swing.when(() -> SwingUtilities.invokeAndWait(publication)).thenThrow(cause);
            try {
                assertSame(cause, assertThrows(IllegalStateException.class,
                        () -> new SwingUiDispatcher().dispatch(publication)).getCause());
                assertTrue(Thread.currentThread().isInterrupted());
                verifyNoInteractions(publication);
            } finally { Thread.interrupted(); }
        }
    }

    @Test void directEdtPublicationPreservesTheOriginalException() {
        RuntimeException cause = new RuntimeException("rendering failed");
        try (MockedStatic<SwingUtilities> swing = mockStatic(SwingUtilities.class)) {
            swing.when(SwingUtilities::isEventDispatchThread).thenReturn(true);
            assertSame(cause, assertThrows(RuntimeException.class,
                    () -> new SwingUiDispatcher().dispatch(() -> { throw cause; })));
        }
    }
}
