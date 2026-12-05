package usecase.monitoring;

import usecase.common.FailureOutputBoundary;

/** Defines successful output for the monitoring use case. */
public interface MonitoringOutputBoundary extends FailureOutputBoundary {
  /** Prepares the monitoring view from calculated output. */
  void prepareSuccessView(MonitoringOutputData output);
}
