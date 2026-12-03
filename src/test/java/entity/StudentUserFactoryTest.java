package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StudentUserFactoryTest {
    private static final LocalDate DEADLINE = LocalDate.of(2026, 12, 10);
    private final StudentUserFactory factory = new StudentUserFactory(5);

    @Test
    void newAccountsReceiveUniqueUserIdsCountryAndIndependentTaskSequences() {
        StudentTaskUser first = factory.createStudentUser("First", "password", Country.GB);
        StudentTaskUser second = factory.createStudentUser("Second", "password", Country.CA);

        assertEquals(5, first.getUniqueUserId());
        assertEquals(6, second.getUniqueUserId());
        assertEquals(7, factory.getNextUniqueId());
        assertEquals(Country.GB, first.getCountryCode());
        assertEquals(Country.CA, second.getCountryCode());
        assertTrue(first.getTasks().isEmpty());
        assertTrue(second.getTasks().isEmpty());
        assertNotSame(first.studentTaskFactory, second.studentTaskFactory);
        StudentTask firstTask = first.studentTaskFactory.createStudentTask("First task", "", DEADLINE);
        StudentTask secondTask = second.studentTaskFactory.createStudentTask("Second task", "", DEADLINE);
        assertEquals(1, firstTask.getUniqueTaskId());
        assertEquals(1, secondTask.getUniqueTaskId());
        assertEquals(first.getUniqueUserId(), firstTask.getUniqueUserId());
        assertEquals(second.getUniqueUserId(), secondTask.getUniqueUserId());
    }

    @ParameterizedTest
    @MethodSource("credentials")
    void storesCredentialsUnchangedWithoutAdditionalValidation(String username, String password) {
        StudentTaskUser user = factory.createStudentUser(username, password, Country.CA);
        assertEquals(username, user.getUsername());
        assertEquals(password, user.getPassword());
    }

    static Stream<Arguments> credentials() {
        return Stream.of(Arguments.of(null, null), Arguments.of("", ""),
                Arguments.of("  student  ", "  password  "));
    }

    @Test
    void nullCountryIsRejectedBeforeAllocatingUserId() {
        assertThrows(IllegalArgumentException.class,
                () -> factory.createStudentUser("Student", "password", null));
        assertEquals(5, factory.getNextUniqueId());
    }

    @Test
    void defaultFactoryStartsUserIdsAtOne() {
        StudentTaskUser user = new StudentUserFactory().createStudentUser("Student", "password", Country.CA);
        assertEquals(1, user.getUniqueUserId());
    }

    @Test
    void restorationPreservesAccountTasksAndSavedCounterWithoutAllocatingIds() {
        StudentTask saved = new StudentTask(2, 3, "Saved task", "", DEADLINE);
        StudentTaskUser restored = factory.restoreStudentUser(
                3, "Saved user", "Saved password", Country.FR, List.of(saved), 9);

        assertEquals(3, restored.getUniqueUserId());
        assertEquals("Saved user", restored.getUsername());
        assertEquals("Saved password", restored.getPassword());
        assertEquals(Country.FR, restored.getCountryCode());
        assertSame(saved, restored.getTask(2));
        assertEquals(9, restored.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(5, factory.getNextUniqueId());
        StudentTask next = restored.studentTaskFactory.createStudentTask("Next", "", DEADLINE);
        assertEquals(9, next.getUniqueTaskId());
        assertEquals(3, next.getUniqueUserId());
    }

    @Test
    void restoresUserBeforeTasksWithoutResettingSavedCounter() {
        StudentTaskUser restored = factory.restoreStudentUser(
                3, "Student", "password", Country.CA, null, 20);
        StudentTask saved = restored.studentTaskFactory.restoreStudentTask(
                4, "Saved", "", DEADLINE, 2.5, (byte) 25, DifficultyLevel.AVERAGE);
        restored.addTask(saved);
        restored.removeTask(saved);

        assertTrue(restored.getTasks().isEmpty());
        assertEquals(20, restored.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(5, factory.getNextUniqueId());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 5, 6, Integer.MAX_VALUE})
    void rejectsRestoredUserIdOutsideCommittedAllocatedRange(int id) {
        assertThrows(IllegalArgumentException.class, () -> factory.restoreStudentUser(
                id, "Student", "password", Country.CA, List.of(), 1));
        assertEquals(5, factory.getNextUniqueId());
    }

    @Test
    void restorationRejectsNullCountryWithoutChangingCounter() {
        assertThrows(IllegalArgumentException.class, () -> factory.restoreStudentUser(
                3, "Student", "password", null, List.of(), 1));
        assertEquals(5, factory.getNextUniqueId());
    }

    @Test
    void restorationCannotUseTentativelyAllocatedUserId() {
        try (UserFactory.CounterMemento change = factory.beginCounterChange()) {
            factory.createStudentUser("Candidate", "password", Country.CA);
            assertEquals(6, change.getProposedNextUniqueId());
            assertThrows(IllegalArgumentException.class, () -> factory.restoreStudentUser(
                    5, "Not committed", "password", Country.CA, List.of(), 1));
        }
        assertEquals(5, factory.getNextUniqueId());
    }

    @Test
    void failedSaveScopeDoesNotPublishCounterAndNextCreationReusesCandidateId() {
        try (UserFactory.CounterMemento change = factory.beginCounterChange()) {
            StudentTaskUser candidate = factory.createStudentUser("Candidate", "password", Country.CA);
            assertEquals(5, candidate.getUniqueUserId());
            assertEquals(6, change.getProposedNextUniqueId());
            assertEquals(5, factory.getNextUniqueId());
            // No commit: the caller did not persist or publish this private candidate.
        }
        assertEquals(5, factory.createStudentUser("Retry", "password", Country.CA).getUniqueUserId());
    }
}
