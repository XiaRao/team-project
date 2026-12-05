package interfaceadapter.createtask;

import usecase.common.ErrorOutputData;
import usecase.common.TaskFields;

/** Represents the create-task screen's draft, message, and validation error. */
public final class CreateTaskState {
  public final TaskFields draft;
  public final String message;
  public final ErrorOutputData error;

  /** Creates an empty task-creation state. */
  public CreateTaskState() {
    this(TaskFields.empty(), "", null);
  }

  /**
   * Creates task-creation state from its display values.
   *
   * @param draft unsaved task fields
   * @param message confirmation message
   * @param error validation error, if present
   */
  public CreateTaskState(TaskFields draft, String message, ErrorOutputData error) {
    this.draft = draft;
    this.message = message;
    this.error = error;
  }

  /**
   * Returns this state with replacement draft fields.
   *
   * @param draft replacement unsaved fields
   * @return state containing the replacement draft
   */
  public CreateTaskState withDraft(TaskFields draft) {
    return new CreateTaskState(draft, message, error);
  }

  /**
   * Returns this state with a validation error.
   *
   * @param error error to display
   * @return state containing the error
   */
  public CreateTaskState withError(ErrorOutputData error) {
    return new CreateTaskState(draft, "", error);
  }
}
