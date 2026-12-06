package interfaceadapter.session;

import usecase.session.NotAuthenticated;
import usecase.session.SessionManagerBoundary;

/** Stores the identity of the currently authenticated user. */
public final class SessionManager implements SessionManagerBoundary {
  private volatile Integer currentUserId;

  @Override
  public int getCurrentUserUniqueId() {
    Integer userId = currentUserId;
    if (userId == null) {
      throw new NotAuthenticated();
    }
    return userId;
  }

  @Override
  public void setCurrentUserUniqueId(int userId) {
    if (userId <= 0) {
      throw new IllegalArgumentException("User ID must be positive.");
    }
    currentUserId = userId;
  }

  @Override
  public void clearUser() {
    currentUserId = null;
  }
}
