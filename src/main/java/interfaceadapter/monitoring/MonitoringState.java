package interfaceadapter.monitoring;

import entity.SortingStrategy;
import java.util.List;

/** Represents the task rows, selected modes, and AI comment shown in monitoring. */
public final class MonitoringState {
  public final List<MonitoringRow> rows;
  public final SortingStrategy selection;
  public final SortingStrategy ordering;
  public final String comment;

  /** Creates an empty monitoring state using due-date defaults. */
  public MonitoringState() {
    this(List.of(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE, "");
  }

  /** Creates a complete monitoring-view state. */
  public MonitoringState(List<MonitoringRow> rows, SortingStrategy selection,
                         SortingStrategy ordering, String comment) {
    this.rows = List.copyOf(rows);
    this.selection = selection;
    this.ordering = ordering;
    this.comment = comment;
  }

  /** Returns this state with replacement selection and ordering choices. */
  public MonitoringState withChoices(SortingStrategy selection, SortingStrategy ordering) {
    return new MonitoringState(rows, selection, ordering, comment);
  }
}
