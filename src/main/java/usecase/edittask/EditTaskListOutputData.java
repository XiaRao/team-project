package usecase.edittask;

import java.util.List;
import usecase.common.TaskData;

/** Carries immutable task rows to the edit-task presenter. */
public final class EditTaskListOutputData {
  public final List<TaskData> tasks;

  /** Creates output containing tasks available for editing. */
  public EditTaskListOutputData(List<TaskData> tasks) {
    this.tasks = List.copyOf(tasks);
  }
}
