package interfaceadapter.monitoring;

import interfaceadapter.ViewModel;

/** Publishes state for the monitoring screen. */
public final class MonitoringViewModel extends ViewModel<MonitoringState> {
  /** Creates the view model with an empty monitoring state. */
  public MonitoringViewModel() {
    super(new MonitoringState());
  }
}
