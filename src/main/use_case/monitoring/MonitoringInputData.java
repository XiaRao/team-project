package use_case.monitoring;
import entity.SortingStrategy;
public final class MonitoringInputData {
    public enum Intent { OPEN, UPDATE }
    public final SortingStrategy selection, ordering;
    public final Intent intent;
    public MonitoringInputData(SortingStrategy selection, SortingStrategy ordering, Intent intent) {
        this.selection = selection; this.ordering = ordering; this.intent = intent;
    }
}
