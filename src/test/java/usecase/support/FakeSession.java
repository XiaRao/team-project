package usecase.support;

import usecase.session.NotAuthenticated;
import usecase.session.SessionManagerBoundary;

/** In-memory session double; interactor tests do not depend on Interface Adapters. */
public final class FakeSession implements SessionManagerBoundary {
    private Integer userId;

    @Override public int getCurrentUserUniqueId() {
        if (userId == null) throw new NotAuthenticated();
        return userId;
    }

    @Override public void setCurrentUserUniqueId(int value) { userId = value; }
    @Override public void clearUser() { userId = null; }
}
