package usecase.support;

import entity.*;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;
import usecase.common.TaskFields;

/** Shared inputs and real Entity fixtures for the interactor unit tests. */
public final class InteractorTestData {
    private InteractorTestData() { }

    public static TaskFields fields(String title, String hours, String progress) { return new TaskFields(title, "", LocalDate.now().plusDays(4).toString(), hours, progress, DifficultyLevel.AVERAGE); }
    public static StudentTask task(StudentTaskUser owner, int progress) {
        StudentTask task = owner.studentTaskFactory.createStudentTask("Original", "description", LocalDate.now(), 10, (byte) progress, DifficultyLevel.DIFFICULT);
        owner.addTask(task); return task;
    }
    public static StudentTask task(StudentTaskUser owner, LocalDate today, String title, int days, double hours, int progress, DifficultyLevel difficulty) {
        StudentTask task = owner.studentTaskFactory.createStudentTask(title, title + " description", today.plusDays(days), hours, (byte) progress, difficulty);
        owner.addTask(task); return task;
    }
    public static void sample(StudentTaskUser owner, LocalDate today) {
        task(owner, today, "Overdue later", 0, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "Overdue earlier", -1, 99, 0, DifficultyLevel.DIFFICULT);
        task(owner, today, "Completed overdue", -2, 1, 100, DifficultyLevel.EASY);
        task(owner, today, "A", 1, 1, 0, DifficultyLevel.EASY);
        task(owner, today, "B", 2, 8, 0, DifficultyLevel.AVERAGE);
        task(owner, today, "C", 3, 12, 0, DifficultyLevel.DIFFICULT);
        task(owner, today, "D", 4, 3, 0, DifficultyLevel.DIFFICULT);
        task(owner, today, "E", 5, 40, 0, DifficultyLevel.EASY);
        task(owner, today, "Completed upcoming", 1, 100, 100, DifficultyLevel.DIFFICULT);
    }
    public static Stream<Arguments> invalidFields() {
        String date = LocalDate.now().toString();
        return Stream.of(
            Arguments.of(new TaskFields("", "", date, "1", "0", DifficultyLevel.EASY), "title"),
            Arguments.of(new TaskFields(null, "", date, "1", "0", DifficultyLevel.EASY), "title"),
            Arguments.of(new TaskFields("Task", null, date, "1", "0", DifficultyLevel.EASY), "description"),
            Arguments.of(new TaskFields("Task", "", "2026-02-30", "1", "0", DifficultyLevel.EASY), "deadline"),
            Arguments.of(new TaskFields("Task", "", null, "1", "0", DifficultyLevel.EASY), "deadline"),
            Arguments.of(new TaskFields("Task", "", "", "1", "0", DifficultyLevel.EASY), "deadline"),
            Arguments.of(new TaskFields("Task", "", date, "0", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "NaN", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "Infinity", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "-1", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "abc", "0", DifficultyLevel.EASY), "hours"),
            Arguments.of(new TaskFields("Task", "", date, "1", "0.5", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "-1", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "101", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "256", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "9999999999999999999", DifficultyLevel.EASY), "progress"),
            Arguments.of(new TaskFields("Task", "", date, "1", "abc", DifficultyLevel.EASY), "progress"),
            Arguments.of(null, "general"));
    }
}
