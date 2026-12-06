package usecase.common;

/**
 * A persistence failure; adapters retain the cause, presenters use only the operation.
 */
public final class StorageFailure extends RuntimeException {
  /** Identifies whether failed persistence was reading or writing. */
  public enum Operation {
    READ,
    WRITE
  }

  public final Operation operation;

  /** Creates a persistence failure with its operation and original cause. */
  public StorageFailure(Operation operation, Throwable cause) {
    super("Local storage " + operation + " failed", cause);
    this.operation = operation;
  }
}
