package interface_adapter;

import entity.DifficultyLevel;
import entity.StudentTaskFactory;
import use_case.common.TaskData;
import use_case.common.TaskFields;

import java.time.LocalDate;

/** Stable DTOs for adapter tests; no interactor, repository, API, or Swing component is involved. */
final class AdapterTestData {
    private AdapterTestData() { }

    static TaskData task(int id, String title) {
        return TaskData.from(new StudentTaskFactory(id, 7).createStudentTask(title, "Details for " + title,
                LocalDate.of(2030, 2, 3), 12.5, (byte) 40, DifficultyLevel.DIFFICULT));
    }

    static TaskFields draft(String title) {
        return new TaskFields(title, "typed description", "invalid date", "NaN", "1.5", null);
    }

    static void assertEmptyDraft(TaskFields fields) {
        org.junit.jupiter.api.Assertions.assertAll(
                () -> org.junit.jupiter.api.Assertions.assertEquals("", fields.title),
                () -> org.junit.jupiter.api.Assertions.assertEquals("", fields.description),
                () -> org.junit.jupiter.api.Assertions.assertEquals("", fields.deadline),
                () -> org.junit.jupiter.api.Assertions.assertEquals("", fields.estimatedHours),
                () -> org.junit.jupiter.api.Assertions.assertEquals("", fields.progress),
                () -> org.junit.jupiter.api.Assertions.assertNull(fields.difficulty));
    }
}
