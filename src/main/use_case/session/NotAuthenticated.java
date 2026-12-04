package use_case.session;
public final class NotAuthenticated extends RuntimeException {
    public NotAuthenticated() { super("Please log in first."); }
}
