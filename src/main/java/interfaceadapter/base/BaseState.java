package interfaceadapter.base;

/** Holds the authenticated user's information displayed on the base screen. */
public final class BaseState {
  public final int userId;
  public final String username;
  public final String message;

  /** Creates an empty base-screen state. */
  public BaseState() {
    this(0, "", "");
  }

  /**
   * Creates the state displayed by the base screen.
   *
   * @param userId authenticated user's identifier
   * @param username authenticated user's name
   * @param message message shown to the user
   */
  public BaseState(int userId, String username, String message) {
    this.userId = userId;
    this.username = username;
    this.message = message;
  }
}
