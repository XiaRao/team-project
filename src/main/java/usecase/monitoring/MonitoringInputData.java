package usecase.monitoring;

import entity.SortingStrategy;

/** Carries monitoring selection, ordering, and display intent. */
public final class MonitoringInputData {
  /** Identifies whether monitoring is being opened or updated. */
  public enum Intent {
    OPEN,
    UPDATE
  }

  public final SortingStrategy selection;
  public final SortingStrategy ordering;
  public final Intent intent;

  /** Creates a monitoring request. */
  public MonitoringInputData(SortingStrategy selection, SortingStrategy ordering, Intent intent) {
    this.selection = selection;
    this.ordering = ordering;
    this.intent = intent;
  }
}
