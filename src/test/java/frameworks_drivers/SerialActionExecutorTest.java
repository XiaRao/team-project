package frameworks_drivers;

import frameworks_drivers.swing.SerialActionExecutor;
import interface_adapter.ViewModelManager;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Controls executor tasks and UI callbacks explicitly; real threads/EDT are tested separately. */
class SerialActionExecutorTest {
    final ExecutorService worker = mock(ExecutorService.class);
    final ViewModelManager navigation = mock(ViewModelManager.class);
    final List<Runnable> work = new ArrayList<>(), publications = new ArrayList<>();
    MockedStatic<Executors> executors;
    SerialActionExecutor actions;

    @BeforeEach void createControlledExecutor() {
        doAnswer(call -> { work.add(call.getArgument(0)); return null; }).when(worker).execute(any(Runnable.class));
        executors = mockStatic(Executors.class);
        executors.when(() -> Executors.newSingleThreadExecutor(any(ThreadFactory.class))).thenReturn(worker);
        actions = new SerialActionExecutor(navigation, publications::add);
    }
    @AfterEach void close() {
        if (actions != null) actions.close();
        if (executors != null) executors.close();
    }
    void publishAll() { while (!publications.isEmpty()) publications.remove(0).run(); }

    @Test void actionAndBusySignalsWaitForTheirInjectedSchedulers() {
        Runnable action = mock(Runnable.class);
        actions.execute(action);
        assertEquals(1, work.size()); assertEquals(1, publications.size());
        verifyNoInteractions(action, navigation);
        publishAll(); verify(navigation).notifyBusy(true); verifyNoInteractions(action);
        work.remove(0).run();
        verify(action, times(1)).run(); verify(navigation, never()).notifyBusy(false);
        publishAll();
        org.mockito.InOrder order = inOrder(navigation, action);
        order.verify(navigation).notifyBusy(true); order.verify(action).run(); order.verify(navigation).notifyBusy(false);
        verify(navigation, never()).notifyWarning(anyString());
    }

    @Test void queuedActionsKeepBusyUntilTheLastOneCompletes() {
        Runnable first = mock(Runnable.class), second = mock(Runnable.class);
        actions.execute(first); actions.execute(second);
        assertEquals(2, work.size()); assertEquals(1, publications.size()); publishAll();
        work.remove(0).run();
        assertTrue(publications.isEmpty()); verify(navigation, never()).notifyBusy(false);
        verifyNoInteractions(second);
        work.remove(0).run(); publishAll();
        org.mockito.InOrder order = inOrder(first, second, navigation);
        order.verify(navigation).notifyBusy(true); order.verify(first).run(); order.verify(second).run();
        order.verify(navigation).notifyBusy(false);
        verify(navigation, times(1)).notifyBusy(true);
    }

    @Test void actionFailurePublishesWarningAndDoesNotPreventTheNextQueuedAction() {
        Runnable next = mock(Runnable.class);
        actions.execute(() -> { throw new IllegalArgumentException("failure"); }); actions.execute(next);
        publishAll(); work.remove(0).run();
        verify(navigation, never()).notifyWarning(anyString());
        publishAll(); verify(navigation).notifyWarning("Unable to complete the action.");
        verify(navigation, never()).notifyBusy(false);
        work.remove(0).run(); publishAll();
        verify(next).run(); verify(navigation).notifyBusy(false);
    }

    @Test void rejectedSubmissionRestoresBusyAccountingAndAllowsAnotherSubmission() {
        RejectedExecutionException failure = new RejectedExecutionException("rejected");
        doThrow(failure).doAnswer(call -> { work.add(call.getArgument(0)); return null; })
                .when(worker).execute(any(Runnable.class));
        Runnable first = mock(Runnable.class), retry = mock(Runnable.class);
        assertSame(failure, assertThrows(RejectedExecutionException.class, () -> actions.execute(first)));
        publishAll();
        org.mockito.InOrder order = inOrder(navigation);
        order.verify(navigation).notifyBusy(true); order.verify(navigation).notifyBusy(false);
        verifyNoInteractions(first);
        actions.execute(retry); publishAll(); work.remove(0).run(); publishAll();
        verify(retry).run();
        verify(navigation, times(2)).notifyBusy(true); verify(navigation, times(2)).notifyBusy(false);
        verify(navigation, never()).notifyWarning(anyString());
    }

    @Test void staleIdleCallbackCannotClearBusyWhileANewerActionIsPending() {
        actions.execute(() -> { }); publishAll(); work.remove(0).run();
        assertEquals(1, publications.size());
        actions.execute(() -> { });
        publications.remove(0).run();
        verify(navigation, never()).notifyBusy(false);
        publishAll(); work.remove(0).run(); publishAll();
        verify(navigation, times(2)).notifyBusy(true); verify(navigation, times(1)).notifyBusy(false);
    }

    @Test void closeUsesGracefulShutdownAndDoesNotDiscardQueuedTasks() {
        Runnable action = mock(Runnable.class);
        actions.execute(action); actions.close();
        verify(worker).shutdown(); verify(worker, never()).shutdownNow();
        work.remove(0).run(); publishAll(); verify(action).run(); verify(navigation).notifyBusy(false);
    }
}
