package entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StudentTaskTest {
    private static final int TASK_ID = 3;
    private static final int USER_ID = 7;
    private static final LocalDate DEADLINE = LocalDate.of(2026, 12, 10);

    private final StudentTask task = new StudentTask(TASK_ID, USER_ID,
            "Assignment", "Write tests", DEADLINE, 12.5, (byte) 20, DifficultyLevel.EASY);

    @Test
    void defaultConstructorCreatesValidTaskWithDocumentedDefaults() {
        StudentTask defaults = new StudentTask(TASK_ID, USER_ID, "Assignment", "", DEADLINE);

        assertAll(
                () -> assertEquals(TASK_ID, defaults.getUniqueTaskId()),
                () -> assertEquals(USER_ID, defaults.getUniqueUserId()),
                () -> assertEquals("", defaults.getDescription()),
                () -> assertEquals(10.0, defaults.getEstimatedHoursToCompleteTask()),
                () -> assertEquals(0, defaults.getCompletionProgress()),
                () -> assertEquals(DifficultyLevel.AVERAGE, defaults.getDifficultyLevel()),
                () -> assertTrue(defaults.fieldsValidation()));
    }

    @ParameterizedTest(name = "constructor rejects {0}")
    @MethodSource("invalidFields")
    void rejectsInvalidConstruction(String field, String title, String description,
                                    LocalDate deadline, double hours, int progress,
                                    DifficultyLevel difficulty) {
        assertThrows(IllegalArgumentException.class, () -> new StudentTask(
                TASK_ID, USER_ID, title, description, deadline, hours, (byte) progress, difficulty));
    }

    @ParameterizedTest(name = "replacement rejects {0} without changing original")
    @MethodSource("invalidFields")
    void rejectsInvalidReplacementWithoutChangingOriginal(String field, String title,
                                                          String description, LocalDate deadline,
                                                          double hours, int progress,
                                                          DifficultyLevel difficulty) {
        assertThrows(IllegalArgumentException.class, () -> task.withUpdatedFields(
                title, description, deadline, hours, (byte) progress, difficulty));
        assertOriginalFields();
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of("null title", null, "", DEADLINE, 1.0, 0, DifficultyLevel.EASY),
                Arguments.of("empty title", "", "", DEADLINE, 1.0, 0, DifficultyLevel.EASY),
                Arguments.of("null description", "Title", null, DEADLINE, 1.0, 0, DifficultyLevel.EASY),
                Arguments.of("null deadline", "Title", "", null, 1.0, 0, DifficultyLevel.EASY),
                Arguments.of("zero hours", "Title", "", DEADLINE, 0.0, 0, DifficultyLevel.EASY),
                Arguments.of("negative hours", "Title", "", DEADLINE, -1.0, 0, DifficultyLevel.EASY),
                Arguments.of("NaN hours", "Title", "", DEADLINE, Double.NaN, 0, DifficultyLevel.EASY),
                Arguments.of("positive infinite hours", "Title", "", DEADLINE,
                        Double.POSITIVE_INFINITY, 0, DifficultyLevel.EASY),
                Arguments.of("negative infinite hours", "Title", "", DEADLINE,
                        Double.NEGATIVE_INFINITY, 0, DifficultyLevel.EASY),
                Arguments.of("negative progress", "Title", "", DEADLINE, 1.0, -1, DifficultyLevel.EASY),
                Arguments.of("progress above 100", "Title", "", DEADLINE, 1.0, 101, DifficultyLevel.EASY),
                Arguments.of("null difficulty", "Title", "", DEADLINE, 1.0, 0, null));
    }

    @ParameterizedTest(name = "setter rejects {0} without changing any fields")
    @MethodSource("invalidUpdates")
    void rejectedSetterLeavesTaskUnchanged(String field, Consumer<StudentTask> update) {
        assertThrows(IllegalArgumentException.class, () -> update.accept(task));
        assertOriginalFields();
    }

    static Stream<Arguments> invalidUpdates() {
        return Stream.of(
                invalidUpdate("null title", task -> task.setTitle(null)),
                invalidUpdate("empty title", task -> task.setTitle("")),
                invalidUpdate("null description", task -> task.setDescription(null)),
                invalidUpdate("null deadline", task -> task.setDeadline(null)),
                invalidUpdate("zero hours", task -> task.setEstimatedHoursToCompleteTask(0)),
                invalidUpdate("negative hours", task -> task.setEstimatedHoursToCompleteTask(-1)),
                invalidUpdate("NaN hours", task -> task.setEstimatedHoursToCompleteTask(Double.NaN)),
                invalidUpdate("infinite hours", task -> task.setEstimatedHoursToCompleteTask(Double.POSITIVE_INFINITY)),
                invalidUpdate("negative infinite hours", task -> task.setEstimatedHoursToCompleteTask(Double.NEGATIVE_INFINITY)),
                invalidUpdate("negative progress", task -> task.setCompletionProgress((byte) -1)),
                invalidUpdate("progress above 100", task -> task.setCompletionProgress((byte) 101)),
                invalidUpdate("null difficulty", task -> task.setDifficultyLevel(null)));
    }

    private static Arguments invalidUpdate(String field, Consumer<StudentTask> update) {
        return Arguments.of(field, update);
    }

    @Test
    void validSettersUpdateAllEditableFieldsAndPreserveIdentifiers() {
        task.setTitle("Updated");
        task.setDescription("");
        task.setDeadline(DEADLINE.minusYears(2));
        task.setEstimatedHoursToCompleteTask(0.25);
        task.setCompletionProgress((byte) 100);
        task.setDifficultyLevel(DifficultyLevel.DIFFICULT);

        assertAll(
                () -> assertEquals(TASK_ID, task.getUniqueTaskId()),
                () -> assertEquals(USER_ID, task.getUniqueUserId()),
                () -> assertEquals("Updated", task.getTitle()),
                () -> assertEquals("", task.getDescription()),
                () -> assertEquals(DEADLINE.minusYears(2), task.getDeadline()),
                () -> assertEquals(0.25, task.getEstimatedHoursToCompleteTask()),
                () -> assertEquals(100, task.getCompletionProgress()),
                () -> assertEquals(DifficultyLevel.DIFFICULT, task.getDifficultyLevel()),
                () -> assertTrue(task.fieldsValidation()));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 99, 100})
    void acceptsProgressBoundariesDuringConstructionAndUpdates(int progress) {
        StudentTask created = new StudentTask(TASK_ID, USER_ID, "Title", "", DEADLINE,
                1.0, (byte) progress, DifficultyLevel.AVERAGE);
        task.setCompletionProgress((byte) progress);

        assertEquals(progress, created.getCompletionProgress());
        assertEquals(progress, task.getCompletionProgress());
        assertTrue(created.fieldsValidation());
        assertTrue(task.fieldsValidation());
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.MIN_VALUE, 0.001, Double.MAX_VALUE})
    void acceptsFinitePositiveHoursIncludingExtremes(double hours) {
        task.setEstimatedHoursToCompleteTask(hours);
        assertEquals(hours, task.getEstimatedHoursToCompleteTask());
        assertTrue(task.fieldsValidation());
    }

    @Test
    void rejectsZeroOwnerId() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudentTask(TASK_ID, 0, "Title", "", DEADLINE));
    }

    @Test
    void replacementPreservesIdsAndLeavesOriginalAndFactoryCounterUnchanged() {
        StudentTaskFactory factory = new StudentTaskFactory(TASK_ID, USER_ID);
        StudentTask original = factory.createStudentTask("Original", "", DEADLINE);
        int counterBeforeEdit = factory.getNextTaskUniqueId();

        StudentTask replacement = original.withUpdatedFields("Updated", "New description",
                DEADLINE.plusDays(1), 4.5, (byte) 75, DifficultyLevel.DIFFICULT);

        assertNotSame(original, replacement);
        assertEquals(TASK_ID, replacement.getUniqueTaskId());
        assertEquals(USER_ID, replacement.getUniqueUserId());
        assertEquals("Updated", replacement.getTitle());
        assertEquals("New description", replacement.getDescription());
        assertEquals(DEADLINE.plusDays(1), replacement.getDeadline());
        assertEquals(4.5, replacement.getEstimatedHoursToCompleteTask());
        assertEquals(75, replacement.getCompletionProgress());
        assertEquals(DifficultyLevel.DIFFICULT, replacement.getDifficultyLevel());
        assertEquals("Original", original.getTitle());
        assertEquals("", original.getDescription());
        assertEquals(DEADLINE, original.getDeadline());
        assertEquals(10.0, original.getEstimatedHoursToCompleteTask());
        assertEquals(0, original.getCompletionProgress());
        assertEquals(DifficultyLevel.AVERAGE, original.getDifficultyLevel());
        assertEquals(counterBeforeEdit, factory.getNextTaskUniqueId());
    }

    @Test
    void inputValidationChecksSuppliedValuesWithoutModifyingExistingTask() {
        assertTrue(StudentTask.inputValidation("Valid", DEADLINE, 0.5, (byte) 100));
        assertFalse(StudentTask.inputValidation(null, DEADLINE, 1, (byte) 0));
        assertFalse(StudentTask.inputValidation("", DEADLINE, 1, (byte) 0));
        assertFalse(StudentTask.inputValidation("Valid", null, 1, (byte) 0));
        assertFalse(StudentTask.inputValidation("Valid", DEADLINE, Double.NaN, (byte) 0));
        assertFalse(StudentTask.inputValidation("Valid", DEADLINE, 1, (byte) -1));
        assertFalse(StudentTask.inputValidation("Valid", DEADLINE, 1, (byte) 101));
        assertOriginalFields();
    }

    private void assertOriginalFields() {
        assertAll(
                () -> assertEquals(TASK_ID, task.getUniqueTaskId()),
                () -> assertEquals(USER_ID, task.getUniqueUserId()),
                () -> assertEquals("Assignment", task.getTitle()),
                () -> assertEquals("Write tests", task.getDescription()),
                () -> assertEquals(DEADLINE, task.getDeadline()),
                () -> assertEquals(12.5, task.getEstimatedHoursToCompleteTask()),
                () -> assertEquals(20, task.getCompletionProgress()),
                () -> assertEquals(DifficultyLevel.EASY, task.getDifficultyLevel()),
                () -> assertTrue(task.fieldsValidation()));
    }
}
