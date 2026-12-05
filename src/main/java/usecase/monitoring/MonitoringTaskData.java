package usecase.monitoring;

import java.math.BigDecimal;
import usecase.common.TaskData;
import usecase.holiday.HolidayStatus;

/** Represents one immutable row displayed by the monitoring view. */
public final class MonitoringTaskData {
  /** Classifies how a task's suggested daily workload should be displayed. */
  public enum WorkloadKind {
    OVERDUE,
    URGENT,
    FINITE
  }

  public final TaskData task;
  public final WorkloadKind workloadKind;
  public final BigDecimal suggestedHours;
  public final HolidayStatus holidayStatus;

  /** Creates one monitoring row from task, workload, and holiday information. */
  public MonitoringTaskData(TaskData task, WorkloadKind kind, BigDecimal hours,
                            HolidayStatus holidayStatus) {
    this.task = task;
    workloadKind = kind;
    suggestedHours = hours;
    this.holidayStatus = holidayStatus;
  }
}
