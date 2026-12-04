package interface_adapter.monitoring;
import interface_adapter.ViewModel;
public final class MonitoringViewModel extends ViewModel<MonitoringState> {
    public MonitoringViewModel() { super(new MonitoringState()); }
}
