package usecase.createtask;

import usecase.common.FailureOutputBoundary;

/** Defines successful output for the task-creation use case. */
public interface CreateTaskOutputBoundary extends FailureOutputBoundary {
  /** Prepares the view after a task is created successfully. */
  void prepareSuccessView(CreateTaskOutputData output);
}
