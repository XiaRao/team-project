package usecase.logoff;

/** Defines the input boundary for logging out the authenticated user. */
public interface LogOffInputBoundary {
  /** Executes a log-off request. */
  void execute(LogOffInputData input);
}
