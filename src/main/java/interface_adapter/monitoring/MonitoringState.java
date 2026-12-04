package interface_adapter.monitoring;
import entity.SortingStrategy;
import java.util.List;
public final class MonitoringState {
    public final List<MonitoringRow> rows;
    public final SortingStrategy selection, ordering;
    public final String comment;
    public MonitoringState() { this(List.of(), SortingStrategy.BY_DUE_DATE, SortingStrategy.BY_DUE_DATE, ""); }
    public MonitoringState(List<MonitoringRow> rows, SortingStrategy selection, SortingStrategy ordering, String comment) {
        this.rows = List.copyOf(rows); this.selection = selection; this.ordering = ordering; this.comment = comment;
    }
    public MonitoringState withChoices(SortingStrategy selection, SortingStrategy ordering) { return new MonitoringState(rows, selection, ordering, comment); }
}
