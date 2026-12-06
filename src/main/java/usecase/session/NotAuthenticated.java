package usecase.session;

/** Signals that an operation requires an authenticated user session. */
public final class NotAuthenticated extends RuntimeException {
  /** Creates an exception explaining that login is required. */
  public NotAuthenticated() {
    super("Please log in first.");
  }
}
