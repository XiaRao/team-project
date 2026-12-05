package usecase.deletetask;

import usecase.common.FailureOutputBoundary;

/** Defines successful output for the task-deletion use case. */
public interface DeleteTaskOutputBoundary extends FailureOutputBoundary {
  /** Prepares the view after a task is deleted successfully. */
  void prepareSuccessView(DeleteTaskOutputData output);
}
