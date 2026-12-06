package usecase.logoff;

/** Carries the log-off confirmation message to the presenter. */
public final class LogOffOutputData {
  public final String confirmation;

  /** Creates successful log-off output. */
  public LogOffOutputData(String confirmation) {
    this.confirmation = confirmation;
  }
}
