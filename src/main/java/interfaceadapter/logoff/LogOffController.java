package interfaceadapter.logoff;

import interfaceadapter.ActionExecutor;
import usecase.logoff.LogOffInputBoundary;
import usecase.logoff.LogOffInputData;

/** Converts a logout action into the log-off use case. */
public final class LogOffController {
  private final LogOffInputBoundary input;
  private final ActionExecutor actions;

  /**
   * Creates a controller for the log-off use case.
   *
   * @param input log-off use-case boundary
   * @param actions executor for use-case work
   */
  public LogOffController(LogOffInputBoundary input, ActionExecutor actions) {
    this.input = input;
    this.actions = actions;
  }

  /** Requests that the current user be logged off. */
  public void logOff() {
    LogOffInputData data = new LogOffInputData();
    actions.execute(() -> input.execute(data));
  }
}
