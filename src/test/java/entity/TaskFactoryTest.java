package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class TaskFactoryTest {
    private final TaskFactory factory = new StudentTaskFactory(5, 7);

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonpositiveInitialCounter(int counter) {
        assertThrows(IllegalArgumentException.class, () -> new StudentTaskFactory(counter, 7));
    }

    @Test
    void allocatesConsecutiveIdsFromSavedCounter() {
        assertEquals(5, factory.generateNextTaskUniqueId());
        assertEquals(6, factory.generateNextTaskUniqueId());
        assertEquals(7, factory.getNextTaskUniqueId());
    }

    @Test
    void uncommittedScopeExposesCommittedCounterAndRollsBackAllocations() {
        try (TaskFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.generateNextTaskUniqueId();
            factory.generateNextTaskUniqueId();
            assertEquals(5, factory.getNextTaskUniqueId());
            assertEquals(7, change.getProposedNextTaskUniqueId());
        }
        assertEquals(5, factory.getNextTaskUniqueId());
        assertEquals(5, factory.generateNextTaskUniqueId());
    }

    @Test
    void committedScopePublishesCounterAndSurvivesAutomaticClose() {
        try (TaskFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.generateNextTaskUniqueId();
            change.commit();
            assertEquals(6, factory.getNextTaskUniqueId());
        }
        assertEquals(6, factory.generateNextTaskUniqueId());
    }

    @Test
    void exceptionLeavingScopeRestoresCounter() {
        assertThrows(IllegalStateException.class, () -> {
            try (TaskFactory.CounterMemento change = factory.beginCounterChange()) {
                factory.generateNextTaskUniqueId();
                assertEquals(6, change.getProposedNextTaskUniqueId());
                throw new IllegalStateException("Simulated save failure");
            }
        });
        assertEquals(5, factory.getNextTaskUniqueId());
    }

    @Test
    void rejectsNestedScopeWithoutDisturbingProposedCounter() {
        try (TaskFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.generateNextTaskUniqueId();
            assertThrows(IllegalStateException.class, factory::beginCounterChange);
            assertEquals(6, change.getProposedNextTaskUniqueId());
            change.commit();
        }
        assertEquals(6, factory.getNextTaskUniqueId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void closedMementoRejectsFurtherUseAndCloseIsIdempotent(boolean commit) {
        TaskFactory.CounterMemento change = factory.beginCounterChange();
        factory.generateNextTaskUniqueId();
        if (commit) {
            change.commit();
        } else {
            change.close();
        }

        assertThrows(IllegalStateException.class, change::getProposedNextTaskUniqueId);
        assertThrows(IllegalStateException.class, change::commit);
        change.close();
        assertEquals(commit ? 6 : 5, factory.getNextTaskUniqueId());
    }

    @Test
    void oldMementoCannotInterfereWithNewScope() {
        TaskFactory.CounterMemento oldChange = factory.beginCounterChange();
        oldChange.commit();
        try (TaskFactory.CounterMemento current = factory.beginCounterChange()) {
            factory.generateNextTaskUniqueId();
            oldChange.close();
            assertThrows(IllegalStateException.class, oldChange::commit);
            assertThrows(IllegalStateException.class, factory::beginCounterChange);
            assertEquals(6, current.getProposedNextTaskUniqueId());
        }
        assertEquals(5, factory.getNextTaskUniqueId());
    }

    @Test
    void advancePastMovesCounterForwardButNeverBackwards() {
        factory.advancePast(9);
        assertEquals(10, factory.getNextTaskUniqueId());
        factory.advancePast(2);
        factory.advancePast(9);
        assertEquals(10, factory.generateNextTaskUniqueId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void advancePastParticipatesInCounterScope(boolean commit) {
        try (TaskFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.advancePast(12);
            factory.advancePast(6);
            assertEquals(5, factory.getNextTaskUniqueId());
            assertEquals(13, change.getProposedNextTaskUniqueId());
            if (commit) {
                change.commit();
            }
        }
        assertEquals(commit ? 13 : 5, factory.getNextTaskUniqueId());
    }

    @Test
    void advancePastMaximumIdRejectsWithoutChangingCounter() {
        assertThrows(IllegalStateException.class, () -> factory.advancePast(Integer.MAX_VALUE));
        assertEquals(5, factory.getNextTaskUniqueId());
    }

    @Test
    void exhaustionNeverAllocatesMaximumValueOrOverflows() {
        TaskFactory last = new StudentTaskFactory(Integer.MAX_VALUE - 1, 7);
        assertEquals(Integer.MAX_VALUE - 1, last.generateNextTaskUniqueId());
        assertEquals(Integer.MAX_VALUE, last.getNextTaskUniqueId());
        assertThrows(IllegalStateException.class, last::generateNextTaskUniqueId);
        assertEquals(Integer.MAX_VALUE, last.getNextTaskUniqueId());
    }

    @Test
    void rollingBackFinalAllocationMakesLastIdAvailableAgain() {
        TaskFactory last = new StudentTaskFactory(Integer.MAX_VALUE - 1, 7);
        try (TaskFactory.CounterMemento change = last.beginCounterChange()) {
            last.generateNextTaskUniqueId();
            assertEquals(Integer.MAX_VALUE, change.getProposedNextTaskUniqueId());
            assertThrows(IllegalStateException.class, last::generateNextTaskUniqueId);
        }
        assertEquals(Integer.MAX_VALUE - 1, last.generateNextTaskUniqueId());
    }

    @Test
    void differentUsersHaveIndependentCountersAndScopes() {
        TaskFactory other = new StudentTaskFactory(5, 8);
        try (TaskFactory.CounterMemento first = factory.beginCounterChange();
             TaskFactory.CounterMemento second = other.beginCounterChange()) {
            assertEquals(5, factory.generateNextTaskUniqueId());
            assertEquals(5, other.generateNextTaskUniqueId());
            first.commit();
            assertEquals(6, second.getProposedNextTaskUniqueId());
        }
        assertEquals(6, factory.getNextTaskUniqueId());
        assertEquals(5, other.getNextTaskUniqueId());
    }
}
