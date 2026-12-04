package interface_adapter;

import entity.*;
import interface_adapter.create_task.CreateTaskState;
import interface_adapter.edit_task.EditTaskState;
import interface_adapter.login.LoginState;
import interface_adapter.monitoring.*;
import interface_adapter.sign_up.SignUpState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.*;
import use_case.holiday.HolidayStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static interface_adapter.AdapterTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class StateTest {
    final ErrorOutputData oldError = new ErrorOutputData("Old error");
    final ErrorOutputData newError = new ErrorOutputData("New error");

    @Test void loginDraftAndErrorUpdatesCreateNewStatesAndRetainTheRequiredInputs() {
        LoginState original = new LoginState("old", "old password", "Confirmation", oldError);
        LoginState typed = original.withDraft(" new user ", " new password ");
        assertNotSame(original, typed);
        assertEquals(" new user ", typed.username); assertEquals(" new password ", typed.password);
        assertEquals("Confirmation", typed.message); assertSame(oldError, typed.error);
        LoginState failed = typed.withError(newError);
        assertNotSame(typed, failed);
        assertEquals(typed.username, failed.username); assertEquals(typed.password, failed.password);
        assertEquals("", failed.message); assertSame(newError, failed.error);
        assertEquals("old", original.username); assertEquals("old password", original.password);
        assertEquals("Confirmation", typed.message); assertSame(oldError, typed.error);
    }

    @Test void signupDraftPreservesSelectedCountryAndErrorUpdatesDoNotDiscardCredentials() {
        SignUpState original = new SignUpState("old", "old password", Country.CA, oldError);
        SignUpState typed = original.withDraft("typed", "secret", Country.US);
        assertNotSame(original, typed); assertEquals("typed", typed.username); assertEquals("secret", typed.password);
        assertEquals(Country.US, typed.country); assertSame(oldError, typed.error);
        SignUpState failed = typed.withError(newError);
        assertNotSame(typed, failed);
        assertEquals("typed", failed.username); assertEquals("secret", failed.password);
        assertEquals(Country.US, failed.country); assertSame(newError, failed.error);
        assertEquals("old", original.username); assertEquals(Country.CA, original.country); assertSame(oldError, typed.error);
        assertNull(typed.withDraft("", "", null).country, "Missing choices remain raw input until use-case validation");
    }

    @Test void createDraftUpdatesPreserveFeedbackAndErrorsRetainInvalidRawValues() {
        TaskFields originalDraft = draft("Original"), changedDraft = draft("Changed");
        CreateTaskState original = new CreateTaskState(originalDraft, "Confirmation", oldError);
        CreateTaskState typed = original.withDraft(changedDraft);
        assertNotSame(original, typed); assertSame(changedDraft, typed.draft);
        assertEquals("Confirmation", typed.message); assertSame(oldError, typed.error);
        CreateTaskState failed = typed.withError(newError);
        assertNotSame(typed, failed); assertSame(changedDraft, failed.draft);
        assertEquals("invalid date", failed.draft.deadline); assertEquals("NaN", failed.draft.estimatedHours);
        assertEquals("1.5", failed.draft.progress); assertNull(failed.draft.difficulty);
        assertEquals("", failed.message); assertSame(newError, failed.error);
        assertSame(originalDraft, original.draft); assertEquals("Confirmation", typed.message);
    }

    @ParameterizedTest @ValueSource(ints = {1, 2})
    void selectingAnExistingTaskPrefillsAllFieldsAndClearsPreviousFeedback(int taskId) {
        TaskData first = task(1, "First");
        TaskData completed = TaskData.from(new StudentTaskFactory(2, 7).createStudentTask(
                "Completed", "Completed details", LocalDate.of(2031, 1, 2), 3, (byte) 100, DifficultyLevel.EASY));
        EditTaskState original = new EditTaskState(List.of(first, completed), 1, draft("Unsaved"), "Confirmation", oldError);
        EditTaskState selected = original.select(taskId);
        TaskData expected = taskId == 1 ? first : completed;
        assertNotSame(original, selected); assertEquals(original.tasks, selected.tasks); assertEquals(taskId, selected.selectedTaskId);
        assertEquals(expected.title, selected.draft.title); assertEquals(expected.description, selected.draft.description);
        assertEquals(expected.deadline.toString(), selected.draft.deadline);
        assertEquals(Double.toString(expected.estimatedHours), selected.draft.estimatedHours);
        assertEquals(Integer.toString(expected.progress), selected.draft.progress);
        assertEquals(expected.difficulty, selected.draft.difficulty);
        assertEquals("", selected.message); assertNull(selected.error);
        assertEquals("Unsaved", original.draft.title); assertEquals("Confirmation", original.message); assertSame(oldError, original.error);
    }

    @ParameterizedTest @NullSource @ValueSource(ints = {99})
    void clearingOrSelectingAnUnknownTaskClearsOnlySelectionDraftAndFeedback(Integer taskId) {
        EditTaskState original = new EditTaskState(List.of(task(1, "First")), 1, draft("Unsaved"), "Confirmation", oldError);
        EditTaskState selected = original.select(taskId);
        assertEquals(original.tasks, selected.tasks); assertNull(selected.selectedTaskId);
        assertEmptyDraft(selected.draft); assertEquals("", selected.message); assertNull(selected.error);
        assertEquals(1, original.selectedTaskId); assertEquals("Unsaved", original.draft.title);
    }

    @Test void editDraftAndErrorCopiesPreserveTaskMembershipAndSelectionWithoutMutatingPreviousStates() {
        TaskFields originalDraft = draft("Original"), newDraft = draft("Changed");
        EditTaskState original = new EditTaskState(List.of(task(1, "Task")), 1, originalDraft, "Confirmation", oldError);
        EditTaskState typed = original.withDraft(newDraft);
        assertNotSame(original, typed); assertEquals(original.tasks, typed.tasks); assertEquals(1, typed.selectedTaskId);
        assertSame(newDraft, typed.draft); assertEquals("Confirmation", typed.message); assertSame(oldError, typed.error);
        EditTaskState failed = typed.withError(newError);
        assertNotSame(typed, failed); assertEquals(typed.tasks, failed.tasks); assertEquals(1, failed.selectedTaskId);
        assertSame(newDraft, failed.draft); assertEquals("", failed.message); assertSame(newError, failed.error);
        assertSame(originalDraft, original.draft); assertEquals("Confirmation", typed.message); assertSame(oldError, typed.error);
    }

    static Stream<Arguments> choices() {
        return Stream.of(SortingStrategy.values()).flatMap(selection ->
                Stream.of(SortingStrategy.values()).map(ordering -> Arguments.of(selection, ordering)));
    }
    @ParameterizedTest @MethodSource("choices")
    void monitoringChoiceChangesRetainPublishedRowsAndAiText(SortingStrategy selection, SortingStrategy ordering) {
        MonitoringRow row = new MonitoringRow(task(1, "Task"), "2.0", false, HolidayStatus.UNKNOWN);
        MonitoringState original = new MonitoringState(List.of(row), SortingStrategy.BY_DUE_DATE,
                SortingStrategy.BY_DUE_DATE, "Existing advice");
        MonitoringState changed = original.withChoices(selection, ordering);
        assertNotSame(original, changed); assertEquals(selection, changed.selection); assertEquals(ordering, changed.ordering);
        assertEquals(List.of(row), changed.rows); assertSame(row, changed.rows.get(0)); assertEquals("Existing advice", changed.comment);
        assertEquals(SortingStrategy.BY_DUE_DATE, original.selection); assertEquals(SortingStrategy.BY_DUE_DATE, original.ordering);
    }

    @Test void taskAndMonitoringStatesProtectTheirListMembershipFromExternalChanges() {
        TaskData task = task(1, "Task");
        List<TaskData> tasks = new ArrayList<>(List.of(task));
        EditTaskState edit = new EditTaskState(tasks, null, TaskFields.empty(), "", null);
        tasks.clear(); assertEquals(List.of(task), edit.tasks);
        assertThrows(UnsupportedOperationException.class, () -> edit.tasks.clear());
        MonitoringRow row = new MonitoringRow(task, "URGENT", false, HolidayStatus.HOLIDAY);
        List<MonitoringRow> rows = new ArrayList<>(List.of(row));
        MonitoringState monitoring = new MonitoringState(rows, SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE, "Advice");
        rows.clear(); assertEquals(List.of(row), monitoring.rows);
        assertThrows(UnsupportedOperationException.class, () -> monitoring.rows.clear());
    }
}
