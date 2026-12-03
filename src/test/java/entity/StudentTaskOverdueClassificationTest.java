package entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudentTaskOverdueClassificationTest {
    private static final LocalDate TODAY = LocalDate.of(2024, 2, 29);

    @Test
    void todayAndPastAreOverdueAndTomorrowIsIncomingPreservingRelativeOrder() {
        StudentTask tomorrow = task(1, TODAY.plusDays(1));
        StudentTask today = task(2, TODAY);
        StudentTask yesterday = task(3, TODAY.minusDays(1));
        StudentTask later = task(4, TODAY.plusDays(5));
        List<StudentTask> source = List.of(tomorrow, today, yesterday, later);

        StudentTaskOverdueClassification classification = new StudentTaskOverdueClassification(source, TODAY);

        assertEquals(List.of(today, yesterday), classification.getTasks(TaskDue.OVERDUE));
        assertEquals(List.of(tomorrow, later), classification.getTasks(TaskDue.INCOMING));
        assertEquals(List.of(tomorrow, today, yesterday, later), source);
    }

    @Test
    void deadlineClassificationDoesNotFilterCompletedTasks() {
        StudentTask completed = task(1, TODAY);
        completed.setCompletionProgress((byte) 100);
        StudentTaskOverdueClassification classification = new StudentTaskOverdueClassification(List.of(completed), TODAY);
        assertEquals(List.of(completed), classification.getTasks(TaskDue.OVERDUE));
    }

    @Test
    void deadlineChangesRequireNewClassificationToRecomputeMembership() {
        StudentTask task = task(1, TODAY.plusDays(1));
        StudentTaskOverdueClassification original = new StudentTaskOverdueClassification(List.of(task), TODAY);
        task.setDeadline(TODAY);

        assertEquals(List.of(task), original.getTasks(TaskDue.INCOMING));
        assertTrue(original.getTasks(TaskDue.OVERDUE).isEmpty());
        StudentTaskOverdueClassification refreshed = new StudentTaskOverdueClassification(List.of(task), TODAY);
        assertEquals(List.of(task), refreshed.getTasks(TaskDue.OVERDUE));
    }

    @Test
    void emptyInputProducesBothEmptyGroups() {
        StudentTaskOverdueClassification classification = new StudentTaskOverdueClassification(List.of(), TODAY);
        assertTrue(classification.getTasks(TaskDue.OVERDUE).isEmpty());
        assertTrue(classification.getTasks(TaskDue.INCOMING).isEmpty());
    }

    private static StudentTask task(int id, LocalDate deadline) {
        return new StudentTask(id, 7, "Task " + id, "", deadline);
    }
}
