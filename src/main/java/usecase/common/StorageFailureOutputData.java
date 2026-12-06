package usecase.common;

/** Carries a persistence-failure operation to a presenter. */
public final class StorageFailureOutputData {
  public final StorageFailure.Operation operation;

  /** Creates output describing the failed persistence operation. */
  public StorageFailureOutputData(StorageFailure.Operation operation) {
    this.operation = operation;
  }

  /** Returns the required user-facing storage-failure message. */
  public String message() {
    return operation == StorageFailure.Operation.READ
        ? "WARNING: Local-storage failure. Unable to properly display information."
        : "WARNING: Local-storage failure. Unable to properly save information.";
  }
}
