package integration_tests.headless_swing;
import frameworks_drivers.swing.*;
import interface_adapter.ViewModelManager;
import org.junit.jupiter.api.Test;
import javax.swing.SwingUtilities;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
class SerialActionExecutorTest {
    @Test void ioIsOffEdtSerializedAndUiRemainsBusyUntilTheWholeQueueFinishes() throws Exception {
        ViewModelManager navigation=new ViewModelManager(); List<Boolean> busy=Collections.synchronizedList(new ArrayList<>());
        CountDownLatch firstStarted=new CountDownLatch(1), releaseFirst=new CountDownLatch(1), secondStarted=new CountDownLatch(1), releaseSecond=new CountDownLatch(1), finished=new CountDownLatch(1);
        AtomicReference<Throwable> error=new AtomicReference<>();
        navigation.addListener(new ViewModelManager.Listener(){
            public void stateChanged(){} public void warningRaised(String message){error.set(new AssertionError(message));}
            public void busyChanged(boolean value){if(!SwingUtilities.isEventDispatchThread()) error.set(new AssertionError("UI must run on EDT")); busy.add(value); if(!value) finished.countDown();}
        });
        try(SerialActionExecutor actions=new SerialActionExecutor(navigation,new SwingUiDispatcher())) {
            SwingUtilities.invokeAndWait(() -> actions.execute(() -> {
                if(SwingUtilities.isEventDispatchThread()) error.set(new AssertionError("I/O on EDT")); firstStarted.countDown(); await(releaseFirst,error);
            }));
            assertTrue(firstStarted.await(5,TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> actions.execute(() -> {secondStarted.countDown(); await(releaseSecond,error);}));
            assertEquals(1L,secondStarted.getCount()); releaseFirst.countDown(); assertTrue(secondStarted.await(5,TimeUnit.SECONDS));
            assertEquals(List.of(true),busy); releaseSecond.countDown(); assertTrue(finished.await(5,TimeUnit.SECONDS)); assertEquals(List.of(true,false),busy); assertNull(error.get());
        } finally {releaseFirst.countDown(); releaseSecond.countDown();}
    }
    @Test void unexpectedActionFailureReleasesBusyAndDoesNotStopTheNextAction() throws Exception {
        ViewModelManager navigation=new ViewModelManager(); CountDownLatch idle=new CountDownLatch(1); List<String> warnings=new ArrayList<>(); AtomicBoolean ran=new AtomicBoolean();
        navigation.addListener(new ViewModelManager.Listener(){public void stateChanged(){} public void warningRaised(String message){warnings.add(message);} public void busyChanged(boolean value){if(!value)idle.countDown();}});
        try(SerialActionExecutor actions=new SerialActionExecutor(navigation,new SwingUiDispatcher())) {
            SwingUtilities.invokeAndWait(() -> {actions.execute(() -> {throw new IllegalStateException("failure");}); actions.execute(() -> ran.set(true));});
            assertTrue(idle.await(5,TimeUnit.SECONDS)); assertTrue(ran.get()); assertEquals(List.of("Unable to complete the action."),warnings);
        }
    }
    static void await(CountDownLatch latch,AtomicReference<Throwable> error) {
        try{if(!latch.await(5,TimeUnit.SECONDS))error.set(new AssertionError("Timed out"));}catch(InterruptedException failure){Thread.currentThread().interrupt();error.set(failure);}
    }
}
