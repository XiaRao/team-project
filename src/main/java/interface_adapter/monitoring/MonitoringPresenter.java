package interface_adapter.monitoring;
import interface_adapter.*;
import use_case.monitoring.*;
import java.util.List;
import java.util.stream.Collectors;
public final class MonitoringPresenter extends PresenterSupport implements MonitoringOutputBoundary {
    private final MonitoringViewModel model;
    public MonitoringPresenter(MonitoringViewModel model, ViewModelManager navigation, UiDispatcher ui) { super(navigation, ui); this.model = model; }
    @Override public void prepareSuccessView(MonitoringOutputData output) {
        ui.dispatch(() -> {
            List<MonitoringRow> rows = output.rows.stream().map(row -> new MonitoringRow(row.task,
                    row.workloadKind == MonitoringTaskData.WorkloadKind.FINITE ? row.suggestedHours.toPlainString() : row.workloadKind.name(),
                    row.workloadKind == MonitoringTaskData.WorkloadKind.OVERDUE, row.holidayStatus)).collect(Collectors.toList());
            publish(model, new MonitoringState(rows, output.selection, output.ordering, output.comment));
            if (output.intent == MonitoringInputData.Intent.OPEN) navigate(ViewModelManager.Screen.MONITORING);
            if (output.holidayDataUnavailable) navigation.notifyWarning("Unable to Retrieve Holiday Data.");
        });
    }
}
