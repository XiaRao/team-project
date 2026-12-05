package usecase.monitoring;

import entity.SortingStrategy;
import java.util.List;

/** Carries displayed monitoring rows, advice, and selected modes to the presenter. */
public final class MonitoringOutputData {
  public final List<MonitoringTaskData> rows;
  public final SortingStrategy selection;
  public final SortingStrategy ordering;
  public final MonitoringInputData.Intent intent;
  public final String comment;
  public final boolean holidayDataUnavailable;

  /** Creates successful output for one monitoring execution. */
  public MonitoringOutputData(List<MonitoringTaskData> rows, MonitoringInputData input,
                              String comment, boolean unavailable) {
    this.rows = List.copyOf(rows);
    selection = input.selection;
    ordering = input.ordering;
    intent = input.intent;
    this.comment = comment;
    holidayDataUnavailable = unavailable;
  }
}
