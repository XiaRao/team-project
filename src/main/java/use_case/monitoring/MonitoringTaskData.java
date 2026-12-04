package use_case.monitoring;
import use_case.common.TaskData;
import use_case.holiday.HolidayStatus;
import java.math.BigDecimal;
public final class MonitoringTaskData {
    public enum WorkloadKind { OVERDUE, URGENT, FINITE }
    public final TaskData task;
    public final WorkloadKind workloadKind;
    public final BigDecimal suggestedHours;
    public final HolidayStatus holidayStatus;
    public MonitoringTaskData(TaskData task, WorkloadKind kind, BigDecimal hours, HolidayStatus holidayStatus) {
        this.task = task; workloadKind = kind; suggestedHours = hours; this.holidayStatus = holidayStatus;
    }
}
