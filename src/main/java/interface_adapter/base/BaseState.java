package interface_adapter.base;
public final class BaseState {
    public final int userId;
    public final String username, message;
    public BaseState() { this(0, "", ""); }
    public BaseState(int userId, String username, String message) { this.userId = userId; this.username = username; this.message = message; }
}
