package interface_adapter;

import interface_adapter.session.SessionManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import use_case.session.NotAuthenticated;
import use_case.session.SessionManagerBoundary;

import static org.junit.jupiter.api.Assertions.*;

class SessionManagerTest {
    @Test void newSessionHasNoAuthenticatedUserAndRepeatedClearIsSafe() {
        SessionManager session = new SessionManager();
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        session.clearUser(); session.clearUser();
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
    }

    @ParameterizedTest @ValueSource(ints = {1, 27, Integer.MAX_VALUE})
    void positiveIdsCanBeReadAndAreRemovedOnLogout(int id) {
        SessionManager session = new SessionManager();
        session.setCurrentUserUniqueId(id); assertEquals(id, session.getCurrentUserUniqueId());
        session.clearUser(); assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
    }

    @ParameterizedTest @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void invalidIdsCannotAuthenticateAnEmptySession(int id) {
        SessionManager session = new SessionManager();
        assertThrows(IllegalArgumentException.class, () -> session.setCurrentUserUniqueId(id));
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
    }

    @ParameterizedTest @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void invalidIdsDoNotReplaceAnExistingUser(int id) {
        SessionManager session = new SessionManager(); session.setCurrentUserUniqueId(7);
        assertThrows(IllegalArgumentException.class, () -> session.setCurrentUserUniqueId(id));
        assertEquals(7, session.getCurrentUserUniqueId());
    }

    @Test void sharedBoundaryReferencesObserveAccountSwitchesAndLogoutWithoutRecreation() {
        SessionManager session = new SessionManager();
        SessionManagerBoundary firstComponent = session, secondComponent = session;
        firstComponent.setCurrentUserUniqueId(7);
        assertEquals(7, secondComponent.getCurrentUserUniqueId());
        secondComponent.setCurrentUserUniqueId(19);
        assertEquals(19, firstComponent.getCurrentUserUniqueId());
        firstComponent.clearUser();
        assertThrows(NotAuthenticated.class, secondComponent::getCurrentUserUniqueId);
        secondComponent.setCurrentUserUniqueId(23);
        assertEquals(23, firstComponent.getCurrentUserUniqueId());
    }

    @Test void separateSessionInstancesDoNotShareGlobalUserState() {
        SessionManager first = new SessionManager(), second = new SessionManager();
        first.setCurrentUserUniqueId(7); second.setCurrentUserUniqueId(19);
        first.clearUser();
        assertThrows(NotAuthenticated.class, first::getCurrentUserUniqueId);
        assertEquals(19, second.getCurrentUserUniqueId());
    }
}
