package usecase.logoff;

import usecase.session.SessionManagerBoundary;

/** Clears the authenticated session and presents a log-off confirmation. */
public final class LogOffInteractor implements LogOffInputBoundary {
  private final SessionManagerBoundary session;
  private final LogOffOutputBoundary output;

  /** Creates the log-off use case with its required dependencies. */
  public LogOffInteractor(SessionManagerBoundary session, LogOffOutputBoundary output) {
    this.session = session;
    this.output = output;
  }

  @Override
  public void execute(LogOffInputData input) {
    session.clearUser();
    output.prepareSuccessView(new LogOffOutputData("You are now logged off."));
  }
}
