package usecase.logoff;

import usecase.common.FailureOutputBoundary;

/** Defines successful output for the log-off use case. */
public interface LogOffOutputBoundary extends FailureOutputBoundary {
  /** Prepares the view after logout succeeds. */
  void prepareSuccessView(LogOffOutputData output);
}
