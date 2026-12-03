package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudentTaskUserTest {
    private static final LocalDate DEADLINE = LocalDate.of(2026, 12, 10);
    private final StudentTaskUser user = new StudentTaskUser("Student", "password", 7);

    @Test
    void newUserStartsWithCanadianCountryAndOwnerBoundTaskFactoryAtOne() {
        assertEquals(Country.CA, user.getCountryCode());
        assertEquals(1, user.studentTaskFactory.getNextTaskUniqueId());
        StudentTask candidate = user.studentTaskFactory.createStudentTask("Candidate", "", DEADLINE);
        assertEquals(7, candidate.getUniqueUserId());
        assertTrue(user.getTasks().isEmpty());
        user.addTask(candidate);
        assertSame(candidate, user.getTask(1));
        assertEquals(2, user.studentTaskFactory.getNextTaskUniqueId());
    }

    @Test
    void addingHigherIdAdvancesCounterAndAddingLowerIdDoesNotDecreaseIt() {
        user.addTask(task(9));
        assertEquals(10, user.studentTaskFactory.getNextTaskUniqueId());
        user.addTask(task(2));
        assertEquals(10, user.studentTaskFactory.createStudentTask("Next", "", DEADLINE).getUniqueTaskId());
    }

    @Test
    void deletionDoesNotRecyclePreviouslyAllocatedIds() {
        StudentTask existing = user.studentTaskFactory.createStudentTask("Existing", "", DEADLINE);
        user.addTask(existing);
        user.removeTask(existing);

        assertTrue(user.getTasks().isEmpty());
        assertEquals(2, user.studentTaskFactory.createStudentTask("Next", "", DEADLINE).getUniqueTaskId());
    }

    @Test
    void failedAddLeavesMembershipAndCounterUnchanged() {
        StudentTask existing = task(2);
        user.addTask(existing);
        int counterBefore = user.studentTaskFactory.getNextTaskUniqueId();

        assertThrows(IllegalArgumentException.class, () -> user.addTask(task(2)));
        assertThrows(IllegalArgumentException.class,
                () -> user.addTask(new StudentTask(10, 8, "Other user's task", "", DEADLINE)));
        assertThrows(IllegalArgumentException.class, () -> user.addTask(null));
        assertThrows(IllegalStateException.class, () -> user.addTask(task(Integer.MAX_VALUE)));
        assertEquals(List.of(existing), user.getTasks());
        assertEquals(counterBefore, user.studentTaskFactory.getNextTaskUniqueId());
    }

    @Test
    void addingLastRepresentableTaskIdExhaustsFactoryWithoutOverflow() {
        user.addTask(task(Integer.MAX_VALUE - 1));
        assertEquals(Integer.MAX_VALUE, user.studentTaskFactory.getNextTaskUniqueId());
        assertThrows(IllegalStateException.class,
                () -> user.studentTaskFactory.createStudentTask("Next", "", DEADLINE));
    }

    @Test
    void restorationRetainsSavedCounterAboveExistingTasksIncludingDeletedIdGaps() {
        StudentTask existing = task(3);
        StudentTaskUser restored = new StudentTaskUser("Student", "password", 7, List.of(existing), 20);
        restored.addTask(task(5));
        assertEquals(20, restored.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(20, restored.studentTaskFactory.createStudentTask("Next", "", DEADLINE).getUniqueTaskId());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 2, 3})
    void restorationRejectsNonpositiveCounterOrCounterNotAboveEveryTask(int counter) {
        assertThrows(IllegalArgumentException.class,
                () -> new StudentTaskUser("Student", "password", 7, List.of(task(3)), counter));
    }

    @Test
    void countryUpdateRejectsNullWithoutLosingPreviousCountry() {
        user.setCountryCode(Country.FR);
        assertThrows(IllegalArgumentException.class, () -> user.setCountryCode(null));
        assertEquals(Country.FR, user.getCountryCode());
    }

    private static StudentTask task(int id) {
        return new StudentTask(id, 7, "Task " + id, "", DEADLINE);
    }
}
