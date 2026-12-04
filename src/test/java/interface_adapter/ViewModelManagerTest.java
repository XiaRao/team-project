package interface_adapter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ViewModelManagerTest {
    final ViewModelManager navigation = new ViewModelManager();
    final List<String> events = new ArrayList<>();

    ViewModelManager.Listener recorder(String name) {
        return new ViewModelManager.Listener() {
            public void stateChanged() { events.add(name + ":state:" + navigation.getActiveView()); }
            public void warningRaised(String message) { events.add(name + ":warning:" + message); }
            public void busyChanged(boolean busy) { events.add(name + ":busy:" + busy); }
        };
    }

    @Test void independentManagersStartAtWelcomeAndDoNotShareNavigationOrListeners() {
        ViewModelManager other = new ViewModelManager();
        assertEquals(ViewModelManager.Screen.WELCOME, navigation.getActiveView());
        assertEquals(ViewModelManager.Screen.WELCOME, other.getActiveView());
        navigation.addListener(recorder("first")); other.addListener(recorder("other"));
        navigation.setActiveView(ViewModelManager.Screen.BASE); navigation.notifyStateChanged();
        assertEquals(ViewModelManager.Screen.WELCOME, other.getActiveView());
        assertEquals(List.of("first:state:BASE"), events);
    }

    @ParameterizedTest @EnumSource(ViewModelManager.Screen.class)
    void changingScreenWaitsForExplicitNotificationAndListenersReadTheNewScreen(ViewModelManager.Screen screen) {
        navigation.addListener(recorder("first")); navigation.addListener(recorder("second"));
        navigation.setActiveView(screen);
        assertEquals(screen, navigation.getActiveView()); assertTrue(events.isEmpty());
        navigation.notifyStateChanged();
        assertEquals(List.of("first:state:" + screen, "second:state:" + screen), events);
    }

    @ParameterizedTest @EnumSource(ViewModelManager.Screen.class)
    void warningsReachEveryListenerWithoutChangingOrRepublishingTheActiveScreen(ViewModelManager.Screen screen) {
        navigation.setActiveView(screen);
        navigation.addListener(recorder("first")); navigation.addListener(recorder("second"));
        navigation.notifyWarning("Local storage failed");
        assertEquals(screen, navigation.getActiveView());
        assertEquals(List.of("first:warning:Local storage failed", "second:warning:Local storage failed"), events);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void busyNotificationsUseTheirOwnChannelAndPreserveNavigation(boolean busy) {
        navigation.setActiveView(ViewModelManager.Screen.MONITORING);
        navigation.addListener(recorder("first")); navigation.addListener(recorder("second"));
        navigation.notifyBusy(busy);
        assertEquals(ViewModelManager.Screen.MONITORING, navigation.getActiveView());
        assertEquals(List.of("first:busy:" + busy, "second:busy:" + busy), events);
    }

    @ParameterizedTest @ValueSource(strings = {"state", "warning", "busy"})
    void listenersAddedDuringAnEventJoinOnlyTheNextDelivery(String event) {
        navigation.addListener(new ViewModelManager.Listener() {
            void receive() { events.add("first"); navigation.addListener(recorder("later")); }
            public void stateChanged() { receive(); }
            public void warningRaised(String message) { receive(); }
            public void busyChanged(boolean busy) { receive(); }
        });
        notify(event); assertEquals(List.of("first"), events);
        notify(event);
        String suffix = event.equals("state") ? "state:WELCOME" : event.equals("warning") ? "warning:Warning" : "busy:true";
        assertEquals(List.of("first", "first", "later:" + suffix), events);
    }

    void notify(String event) {
        switch (event) {
            case "state": navigation.notifyStateChanged(); break;
            case "warning": navigation.notifyWarning("Warning"); break;
            case "busy": navigation.notifyBusy(true); break;
            default: fail(event);
        }
    }
}
