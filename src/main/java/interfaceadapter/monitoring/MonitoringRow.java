package interfaceadapter.monitoring;

import usecase.common.TaskData;
import usecase.holiday.HolidayStatus;

/** Holds one row of task information displayed by the monitoring view. */
public final class MonitoringRow {
  public final TaskData task;
  public final String suggestedHours;
  public final boolean overdue;
  public final HolidayStatus holidayStatus;

  /** Creates a row from task, workload, overdue, and holiday information. */
  public MonitoringRow(TaskData task, String suggestedHours, boolean overdue,
                       HolidayStatus holidayStatus) {
    this.task = task;
    this.suggestedHours = suggestedHours;
    this.overdue = overdue;
    this.holidayStatus = holidayStatus;
  }
}
