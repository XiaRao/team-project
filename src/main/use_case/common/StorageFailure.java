package use_case.common;
/** A persistence failure; adapters retain the cause, presenters use only the operation. */
public final class StorageFailure extends RuntimeException {
    public enum Operation { READ, WRITE }
    public final Operation operation;
    public StorageFailure(Operation operation, Throwable cause) {
        super("Local storage " + operation + " failed", cause);
        this.operation = operation;
    }
}
