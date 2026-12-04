package interface_adapter.monitoring;
import use_case.common.TaskData;
import use_case.holiday.HolidayStatus;
public final class MonitoringRow {
    public final TaskData task;
    public final String suggestedHours;
    public final boolean overdue;
    public final HolidayStatus holidayStatus;
    public MonitoringRow(TaskData task, String suggestedHours, boolean overdue, HolidayStatus holidayStatus) {
        this.task = task; this.suggestedHours = suggestedHours; this.overdue = overdue; this.holidayStatus = holidayStatus;
    }
}
