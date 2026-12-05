package usecase.session;

/** Defines access to the application's authenticated-user session. */
public interface SessionManagerBoundary {
  /** Returns the identifier of the authenticated user. */
  int getCurrentUserUniqueId();

  /** Sets the identifier of the authenticated user. */
  void setCurrentUserUniqueId(int userId);

  /** Clears the authenticated-user session. */
  void clearUser();
}
