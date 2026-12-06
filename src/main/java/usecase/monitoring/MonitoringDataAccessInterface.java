package usecase.monitoring;

/** Provides the current user's country and tasks for monitoring. */
public interface MonitoringDataAccessInterface {
  /** Loads all monitoring data needed for a user. */
  MonitoringData loadMonitoringData(int userId);
}
