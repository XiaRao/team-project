package use_case.common;
/** External-service failure, distinct from a local persistence failure. */
public final class ApiFailure extends Exception {
    public ApiFailure(String message) { super(message); }
    public ApiFailure(String message, Throwable cause) { super(message, cause); }
}
