package interfaceadapter.monitoring;

import interfaceadapter.ActionExecutor;
import usecase.monitoring.MonitoringInputBoundary;
import usecase.monitoring.MonitoringInputData;

/** Converts monitoring-screen actions into monitoring use-case requests. */
public final class MonitoringController {
  private final MonitoringInputBoundary input;
  private final ActionExecutor actions;

  /** Creates a controller for monitoring actions. */
  public MonitoringController(MonitoringInputBoundary input, ActionExecutor actions) {
    this.input = input;
    this.actions = actions;
  }

  /** Opens monitoring with the default due-date selection and ordering. */
  public void open() {
    MonitoringInputData data = new MonitoringInputData(entity.SortingStrategy.BY_DUE_DATE,
        entity.SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN);
    actions.execute(() -> input.execute(data));
  }

  /** Updates monitoring with independently selected ranking and ordering modes. */
  public void update(entity.SortingStrategy selection, entity.SortingStrategy ordering) {
    MonitoringInputData data = new MonitoringInputData(
        selection, ordering, MonitoringInputData.Intent.UPDATE);
    actions.execute(() -> input.execute(data));
  }
}
