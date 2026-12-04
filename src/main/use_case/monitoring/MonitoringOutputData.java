package use_case.monitoring;
import entity.SortingStrategy;
import java.util.List;
public final class MonitoringOutputData {
    public final List<MonitoringTaskData> rows;
    public final SortingStrategy selection, ordering;
    public final MonitoringInputData.Intent intent;
    public final String comment;
    public final boolean holidayDataUnavailable;
    public MonitoringOutputData(List<MonitoringTaskData> rows, MonitoringInputData input, String comment, boolean unavailable) {
        this.rows = List.copyOf(rows); selection = input.selection; ordering = input.ordering;
        intent = input.intent; this.comment = comment; holidayDataUnavailable = unavailable;
    }
}
