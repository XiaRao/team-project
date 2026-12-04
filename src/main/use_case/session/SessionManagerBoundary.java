package use_case.session;
public interface SessionManagerBoundary {
    int getCurrentUserUniqueId();
    void setCurrentUserUniqueId(int userId);
    void clearUser();
}
