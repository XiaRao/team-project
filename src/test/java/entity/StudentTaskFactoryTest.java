package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class StudentTaskFactoryTest {
    private static final LocalDate DEADLINE = LocalDate.of(2026, 12, 10);
    private final StudentTaskFactory factory = new StudentTaskFactory(5, 7);

    @Test
    void bothCreationOverloadsAllocateIdsAndUseFactoryOwner() {
        StudentTask defaults = factory.createStudentTask("Default", "", DEADLINE);
        StudentTask explicit = factory.createStudentTask(
                "Explicit", "Description", DEADLINE, 2.5, (byte) 75, DifficultyLevel.DIFFICULT);

        assertEquals(5, defaults.getUniqueTaskId());
        assertEquals(6, explicit.getUniqueTaskId());
        assertEquals(7, defaults.getUniqueUserId());
        assertEquals(7, explicit.getUniqueUserId());
        assertEquals(10.0, defaults.getEstimatedHoursToCompleteTask());
        assertEquals(0, defaults.getCompletionProgress());
        assertEquals(DifficultyLevel.AVERAGE, defaults.getDifficultyLevel());
        assertEquals("Explicit", explicit.getTitle());
        assertEquals("Description", explicit.getDescription());
        assertEquals(DEADLINE, explicit.getDeadline());
        assertEquals(2.5, explicit.getEstimatedHoursToCompleteTask());
        assertEquals(75, explicit.getCompletionProgress());
        assertEquals(DifficultyLevel.DIFFICULT, explicit.getDifficultyLevel());
        assertEquals(7, factory.getNextTaskUniqueId());
    }

    @Test
    void restorationPreservesSavedFieldsAndDoesNotConsumeId() {
        StudentTask restored = factory.restoreStudentTask(
                2, "Saved", "Description", DEADLINE, 6.5, (byte) 40, DifficultyLevel.EASY);

        assertEquals(2, restored.getUniqueTaskId());
        assertEquals(7, restored.getUniqueUserId());
        assertEquals("Saved", restored.getTitle());
        assertEquals("Description", restored.getDescription());
        assertEquals(DEADLINE, restored.getDeadline());
        assertEquals(6.5, restored.getEstimatedHoursToCompleteTask());
        assertEquals(40, restored.getCompletionProgress());
        assertEquals(DifficultyLevel.EASY, restored.getDifficultyLevel());
        assertEquals(5, factory.createStudentTask("Next", "", DEADLINE).getUniqueTaskId());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 5, 6, Integer.MAX_VALUE})
    void rejectsRestoredIdOutsideCommittedAllocatedRangeWithoutChangingCounter(int id) {
        assertThrows(IllegalArgumentException.class, () -> factory.restoreStudentTask(
                id, "Saved", "", DEADLINE, 1, (byte) 0, DifficultyLevel.EASY));
        assertEquals(5, factory.getNextTaskUniqueId());
    }

    @Test
    void invalidRestoredFieldsLeaveCounterUnchanged() {
        assertThrows(IllegalArgumentException.class, () -> factory.restoreStudentTask(
                2, "", "", DEADLINE, 1, (byte) 0, DifficultyLevel.EASY));
        assertEquals(5, factory.getNextTaskUniqueId());
    }

    @Test
    void restorationCannotUseTentativelyAllocatedIds() {
        try (TaskFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.createStudentTask("Candidate", "", DEADLINE);
            assertEquals(6, change.getProposedNextTaskUniqueId());
            assertThrows(IllegalArgumentException.class, () -> factory.restoreStudentTask(
                    5, "Not committed", "", DEADLINE, 1, (byte) 0, DifficultyLevel.EASY));
        }
        assertEquals(5, factory.getNextTaskUniqueId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void validationFailureRollsBackAllocationWhenScoped(boolean explicitFields) {
        assertThrows(IllegalArgumentException.class, () -> {
            try (TaskFactory.CounterMemento change = factory.beginCounterChange()) {
                createWithInvalidTitle(explicitFields);
                change.commit();
            }
        });
        assertEquals(5, factory.getNextTaskUniqueId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void validationFailureConsumesIdOutsideScopeAsDocumented(boolean explicitFields) {
        assertThrows(IllegalArgumentException.class, () -> createWithInvalidTitle(explicitFields));
        assertEquals(6, factory.getNextTaskUniqueId());
    }

    @Test
    void zeroOwnerIsRejectedWhenCreatingOrRestoringTask() {
        StudentTaskFactory invalidOwner = new StudentTaskFactory(5, 0);
        assertThrows(IllegalArgumentException.class,
                () -> invalidOwner.createStudentTask("Title", "", DEADLINE));
        assertThrows(IllegalArgumentException.class, () -> invalidOwner.restoreStudentTask(
                1, "Title", "", DEADLINE, 1, (byte) 0, DifficultyLevel.EASY));
    }

    @Test
    void exhaustedFactoryCanRestoreOldTaskButCannotCreateNewOne() {
        StudentTaskFactory exhausted = new StudentTaskFactory(Integer.MAX_VALUE, 7);
        StudentTask restored = exhausted.restoreStudentTask(Integer.MAX_VALUE - 1,
                "Last saved", "", DEADLINE, 1, (byte) 0, DifficultyLevel.EASY);
        assertEquals(Integer.MAX_VALUE - 1, restored.getUniqueTaskId());
        assertThrows(IllegalStateException.class,
                () -> exhausted.createStudentTask("New", "", DEADLINE));
        assertEquals(Integer.MAX_VALUE, exhausted.getNextTaskUniqueId());
    }

    private void createWithInvalidTitle(boolean explicitFields) {
        if (explicitFields) {
            factory.createStudentTask("", "", DEADLINE, 1, (byte) 0, DifficultyLevel.EASY);
        } else {
            factory.createStudentTask("", "", DEADLINE);
        }
    }
}
