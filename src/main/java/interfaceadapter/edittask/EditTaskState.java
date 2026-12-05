package interfaceadapter.edittask;

import java.util.List;
import usecase.common.ErrorOutputData;
import usecase.common.TaskData;
import usecase.common.TaskFields;

/** Represents the editable task list and draft shown by the edit-task screen. */
public final class EditTaskState {
  public final List<TaskData> tasks;
  public final Integer selectedTaskId;
  public final TaskFields draft;
  public final String message;
  public final ErrorOutputData error;

  /** Creates an empty edit-task state. */
  public EditTaskState() {
    this(List.of(), null, TaskFields.empty(), "", null);
  }

  /**
   * Creates a complete edit-task screen state.
   *
   * @param tasks tasks available for editing
   * @param selectedTaskId selected task identifier, if any
   * @param draft current editable task fields
   * @param message confirmation message
   * @param error validation error, if any
   */
  public EditTaskState(List<TaskData> tasks, Integer selectedTaskId, TaskFields draft,
                       String message, ErrorOutputData error) {
    this.tasks = List.copyOf(tasks);
    this.selectedTaskId = selectedTaskId;
    this.draft = draft;
    this.message = message;
    this.error = error;
  }

  /**
   * Returns a state with the requested task selected and copied into the draft.
   *
   * @param taskId task to select
   * @return state for the selected task
   */
  public EditTaskState select(Integer taskId) {
    TaskData task = tasks.stream().filter(row -> taskId != null && row.taskId == taskId)
        .findFirst().orElse(null);
    return new EditTaskState(tasks, task == null ? null : task.taskId,
        task == null ? TaskFields.empty() : task.fields(), "", null);
  }

  /**
   * Returns this state with replacement draft fields.
   *
   * @param draft replacement editable fields
   * @return state containing the replacement draft
   */
  public EditTaskState withDraft(TaskFields draft) {
    return new EditTaskState(tasks, selectedTaskId, draft, message, error);
  }

  /**
   * Returns this state with a validation error.
   *
   * @param error error to display
   * @return state containing the error
   */
  public EditTaskState withError(ErrorOutputData error) {
    return new EditTaskState(tasks, selectedTaskId, draft, "", error);
  }
}
