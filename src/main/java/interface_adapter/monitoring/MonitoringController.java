package interface_adapter.monitoring;
import interface_adapter.ActionExecutor;
import use_case.monitoring.*;
public final class MonitoringController {
    private final MonitoringInputBoundary input;
    private final ActionExecutor actions;
    public MonitoringController(MonitoringInputBoundary input, ActionExecutor actions) { this.input = input; this.actions = actions; }
    public void open() {
        MonitoringInputData data = new MonitoringInputData(entity.SortingStrategy.BY_DUE_DATE, entity.SortingStrategy.BY_DUE_DATE, MonitoringInputData.Intent.OPEN);
        actions.execute(() -> input.execute(data));
    }
    public void update(entity.SortingStrategy selection, entity.SortingStrategy ordering) {
        MonitoringInputData data = new MonitoringInputData(selection, ordering, MonitoringInputData.Intent.UPDATE);
        actions.execute(() -> input.execute(data));
    }
}
