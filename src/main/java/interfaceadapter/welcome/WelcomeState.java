package interfaceadapter.welcome;

/** Holds the message displayed on the welcome screen. */
public final class WelcomeState {
  public final String message;

  /** Creates a welcome state without a message. */
  public WelcomeState() {
    this("");
  }

  /**
   * Creates a welcome state with a message.
   *
   * @param message message to display
   */
  public WelcomeState(String message) {
    this.message = message;
  }
}
