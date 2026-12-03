package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TaskUserTest {
    private static final int USER_ID = 7;
    private static final LocalDate DEADLINE = LocalDate.of(2026, 12, 10);
    private final StudentTaskUser user = new StudentTaskUser("Student", "password", USER_ID);

    @Test
    void taskListStartsEmptyAndMissingTaskReturnsNull() {
        assertTrue(user.getTasks().isEmpty());
        assertNull(user.getTask(1));
    }

    @Test
    void addingTaskMakesSameObjectAvailableById() {
        StudentTask first = task(1, USER_ID);
        StudentTask second = task(2, USER_ID);
        user.addTask(first);
        user.addTask(second);

        assertSame(first, user.getTask(1));
        assertSame(second, user.getTask(2));
        assertNull(user.getTask(3));
        assertEquals(List.of(first, second), user.getTasks());
    }

    @Test
    void returnedListIsUnmodifiableAndRemainsLive() {
        List<StudentTask> view = user.getTasks();
        StudentTask first = task(1, USER_ID);
        assertThrows(UnsupportedOperationException.class, () -> view.add(first));
        user.addTask(first);
        assertEquals(List.of(first), view);
        assertThrows(UnsupportedOperationException.class, view::clear);
        assertThrows(UnsupportedOperationException.class, () -> view.set(0, first));

        first.setTitle("Changed through original reference");
        assertEquals("Changed through original reference", view.get(0).getTitle());
        user.removeTask(first);
        assertTrue(view.isEmpty());
    }

    @Test
    void nullForeignAndDuplicateTasksAreRejectedWithoutChangingMembership() {
        StudentTask existing = task(1, USER_ID);
        user.addTask(existing);

        assertThrows(IllegalArgumentException.class, () -> user.addTask(null));
        assertThrows(IllegalArgumentException.class, () -> user.addTask(task(2, USER_ID + 1)));
        assertThrows(IllegalArgumentException.class, () -> user.addTask(task(1, USER_ID)));
        assertThrows(IllegalArgumentException.class, () -> user.addTask(existing));
        assertEquals(List.of(existing), user.getTasks());
    }

    @Test
    void differentUsersMayOwnTasksWithSameTaskId() {
        StudentTaskUser other = new StudentTaskUser("Other", "password", USER_ID + 1);
        user.addTask(task(1, USER_ID));
        other.addTask(task(1, USER_ID + 1));

        assertEquals(1, user.getTask(1).getUniqueTaskId());
        assertEquals(1, other.getTask(1).getUniqueTaskId());
        assertNotEquals(user.getTask(1).getUniqueUserId(), other.getTask(1).getUniqueUserId());
    }

    @Test
    void restorationCopiesMembershipButSharesTaskObjects() {
        StudentTask saved = task(1, USER_ID);
        List<StudentTask> supplied = new ArrayList<>(List.of(saved));
        StudentTaskUser restored = new StudentTaskUser("Student", "password", USER_ID, supplied, 5);
        supplied.clear();

        assertEquals(List.of(saved), restored.getTasks());
        saved.setTitle("Edited");
        assertEquals("Edited", restored.getTask(1).getTitle());
    }

    @ParameterizedTest
    @MethodSource("invalidTaskLists")
    void restorationRejectsInvalidMembership(List<StudentTask> tasks) {
        assertThrows(IllegalArgumentException.class,
                () -> new StudentTaskUser("Student", "password", USER_ID, tasks, 5));
    }

    static Stream<Arguments> invalidTaskLists() {
        return Stream.of(
                Arguments.of(Arrays.asList((StudentTask) null)),
                Arguments.of(List.of(task(1, USER_ID + 1))),
                Arguments.of(List.of(task(1, USER_ID), task(1, USER_ID))));
    }

    @Test
    void nullInitialTaskListIsTreatedAsEmpty() {
        StudentTaskUser restored = new StudentTaskUser("Student", "password", USER_ID, null, 5);
        assertTrue(restored.getTasks().isEmpty());
    }

    @Test
    void removalUsesObjectEqualityRatherThanOnlyMatchingIds() {
        StudentTask existing = task(1, USER_ID);
        user.addTask(existing);

        user.removeTask(task(1, USER_ID));
        user.removeTask(task(1, USER_ID + 1));
        user.removeTask(null);
        assertSame(existing, user.getTask(1));

        user.removeTask(existing);
        assertNull(user.getTask(1));
        assertTrue(user.getTasks().isEmpty());
    }

    @Test
    void accountFieldUpdatesPreserveUserIdAndOwnedTasks() {
        StudentTask existing = task(1, USER_ID);
        user.addTask(existing);
        user.setUsername("Updated username");
        user.setPassword("Updated password");

        assertEquals("Updated username", user.getUsername());
        assertEquals("Updated password", user.getPassword());
        assertEquals(USER_ID, user.getUniqueUserId());
        assertSame(existing, user.getTask(1));
    }

    private static StudentTask task(int id, int owner) {
        return new StudentTask(id, owner, "Task " + id, "", DEADLINE);
    }
}
