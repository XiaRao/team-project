package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class UserFactoryTest {
    private final UserFactory factory = new StudentUserFactory(5);

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonpositiveInitialCounter(int counter) {
        assertThrows(IllegalArgumentException.class, () -> new StudentUserFactory(counter));
    }

    @Test
    void allocatesConsecutiveIdsFromSavedCounter() {
        assertEquals(5, factory.generateNextUniqueId());
        assertEquals(6, factory.generateNextUniqueId());
        assertEquals(7, factory.getNextUniqueId());
    }

    @Test
    void uncommittedScopeHidesProposedCounterAndRestoresItOnClose() {
        try (UserFactory.CounterMemento change = factory.beginCounterChange()) {
            assertEquals(5, change.getProposedNextUniqueId());
            assertEquals(5, factory.generateNextUniqueId());
            assertEquals(6, factory.generateNextUniqueId());
            assertEquals(5, factory.getNextUniqueId());
            assertEquals(7, change.getProposedNextUniqueId());
        }

        assertEquals(5, factory.getNextUniqueId());
        assertEquals(5, factory.generateNextUniqueId());
    }

    @Test
    void committedScopePublishesCounterAndAutomaticCloseDoesNotRollItBack() {
        try (UserFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.generateNextUniqueId();
            change.commit();
            assertEquals(6, factory.getNextUniqueId());
        }

        assertEquals(6, factory.generateNextUniqueId());
    }

    @Test
    void exceptionLeavingScopeRestoresCounter() {
        assertThrows(IllegalStateException.class, () -> {
            try (UserFactory.CounterMemento change = factory.beginCounterChange()) {
                factory.generateNextUniqueId();
                assertEquals(6, change.getProposedNextUniqueId());
                throw new IllegalStateException("Simulated save failure");
            }
        });

        assertEquals(5, factory.getNextUniqueId());
    }

    @Test
    void rejectsNestedScopeWithoutDisturbingExistingScope() {
        try (UserFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.generateNextUniqueId();
            assertThrows(IllegalStateException.class, factory::beginCounterChange);
            assertEquals(6, change.getProposedNextUniqueId());
            change.commit();
        }
        assertEquals(6, factory.getNextUniqueId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void closedMementoRejectsProposedGetterAndCommit(boolean commit) {
        UserFactory.CounterMemento change = factory.beginCounterChange();
        factory.generateNextUniqueId();
        if (commit) {
            change.commit();
        } else {
            change.close();
        }

        assertThrows(IllegalStateException.class, change::getProposedNextUniqueId);
        assertThrows(IllegalStateException.class, change::commit);
        assertDoesNotThrow(change::close);
        assertEquals(commit ? 6 : 5, factory.getNextUniqueId());
    }

    @Test
    void closingOldMementoAgainDoesNotCloseOrRollbackNewScope() {
        UserFactory.CounterMemento oldChange = factory.beginCounterChange();
        oldChange.close();

        try (UserFactory.CounterMemento current = factory.beginCounterChange()) {
            factory.generateNextUniqueId();
            oldChange.close();
            assertEquals(6, current.getProposedNextUniqueId());
            assertThrows(IllegalStateException.class, factory::beginCounterChange);
            current.commit();
        }
        assertEquals(6, factory.getNextUniqueId());
    }

    @Test
    void lastAvailableIdDoesNotOverflowAndExhaustionLeavesCounterUnchanged() {
        UserFactory almostExhausted = new StudentUserFactory(Integer.MAX_VALUE - 1);
        assertEquals(Integer.MAX_VALUE - 1, almostExhausted.generateNextUniqueId());
        assertEquals(Integer.MAX_VALUE, almostExhausted.getNextUniqueId());
        assertThrows(IllegalStateException.class, almostExhausted::generateNextUniqueId);
        assertEquals(Integer.MAX_VALUE, almostExhausted.getNextUniqueId());
    }

    @Test
    void rollingBackLastAvailableIdMakesItAvailableAgain() {
        UserFactory almostExhausted = new StudentUserFactory(Integer.MAX_VALUE - 1);
        try (UserFactory.CounterMemento change = almostExhausted.beginCounterChange()) {
            almostExhausted.generateNextUniqueId();
            assertEquals(Integer.MAX_VALUE, change.getProposedNextUniqueId());
            assertThrows(IllegalStateException.class, almostExhausted::generateNextUniqueId);
        }
        assertEquals(Integer.MAX_VALUE - 1, almostExhausted.generateNextUniqueId());
    }

    @Test
    void counterScopesAreIndependentBetweenFactories() {
        UserFactory other = new StudentUserFactory(20);
        try (UserFactory.CounterMemento first = factory.beginCounterChange();
             UserFactory.CounterMemento second = other.beginCounterChange()) {
            factory.generateNextUniqueId();
            other.generateNextUniqueId();
            first.commit();
            assertEquals(21, second.getProposedNextUniqueId());
        }
        assertEquals(6, factory.getNextUniqueId());
        assertEquals(20, other.getNextUniqueId());
    }
}
