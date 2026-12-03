package entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudentTaskCompletionClassificationTest {
    @Test
    void separatesCompletionBoundaryAndPreservesRelativeOrderWithoutChangingSource() {
        StudentTask zero = task(1, 0);
        StudentTask completed = task(2, 100);
        StudentTask almostDone = task(3, 99);
        StudentTask anotherCompleted = task(4, 100);
        List<StudentTask> source = new ArrayList<>(List.of(zero, completed, almostDone, anotherCompleted));

        StudentTaskCompletionClassification classification = new StudentTaskCompletionClassification(source);

        assertEquals(List.of(zero, almostDone), classification.getTasks(TaskCompletion.INCOMPLETE));
        assertEquals(List.of(completed, anotherCompleted), classification.getTasks(TaskCompletion.COMPLETED));
        assertEquals(List.of(zero, completed, almostDone, anotherCompleted), source);
        source.clear();
        assertEquals(2, classification.getTasks(TaskCompletion.INCOMPLETE).size());
    }

    @Test
    void membershipIsComputedAtConstructionWhileTaskObjectsRemainShared() {
        StudentTask task = task(1, 99);
        StudentTaskCompletionClassification classification = new StudentTaskCompletionClassification(List.of(task));
        task.setCompletionProgress((byte) 100);

        assertSame(task, classification.getTasks(TaskCompletion.INCOMPLETE).get(0));
        assertTrue(classification.getTasks(TaskCompletion.COMPLETED).isEmpty());
        StudentTaskCompletionClassification refreshed = new StudentTaskCompletionClassification(List.of(task));
        assertTrue(refreshed.getTasks(TaskCompletion.INCOMPLETE).isEmpty());
        assertEquals(List.of(task), refreshed.getTasks(TaskCompletion.COMPLETED));
    }

    @Test
    void emptyInputProducesBothEmptyGroups() {
        StudentTaskCompletionClassification classification = new StudentTaskCompletionClassification(List.of());
        assertTrue(classification.getTasks(TaskCompletion.INCOMPLETE).isEmpty());
        assertTrue(classification.getTasks(TaskCompletion.COMPLETED).isEmpty());
    }

    private static StudentTask task(int id, int progress) {
        return new StudentTask(id, 7, "Task " + id, "", LocalDate.of(2026, 12, 10),
                1.0, (byte) progress, DifficultyLevel.AVERAGE);
    }
}
