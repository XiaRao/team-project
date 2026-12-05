package usecase.monitoring;

/** Defines the input boundary for preparing the monitoring view. */
public interface MonitoringInputBoundary {
  /** Executes a monitoring request. */
  void execute(MonitoringInputData input);
}
