package usecase.edittask;

import usecase.common.FailureOutputBoundary;

/** Defines successful output for loading and editing tasks. */
public interface EditTaskOutputBoundary extends FailureOutputBoundary {
  /** Prepares the view after saving an edited task. */
  void prepareSuccessView(EditTaskOutputData output);

  /** Prepares the view with the current editable task list. */
  void prepareTaskList(EditTaskListOutputData output);
}
