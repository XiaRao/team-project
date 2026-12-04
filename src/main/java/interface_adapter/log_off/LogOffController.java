package interface_adapter.log_off;
import interface_adapter.ActionExecutor;
import use_case.log_off.*;
public final class LogOffController {
    private final LogOffInputBoundary input;
    private final ActionExecutor actions;
    public LogOffController(LogOffInputBoundary input, ActionExecutor actions) { this.input = input; this.actions = actions; }
    public void logOff() {
        LogOffInputData data = new LogOffInputData();
        actions.execute(() -> input.execute(data));
    }
}
