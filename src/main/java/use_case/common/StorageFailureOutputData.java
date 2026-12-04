package use_case.common;
public final class StorageFailureOutputData {
    public final StorageFailure.Operation operation;
    public StorageFailureOutputData(StorageFailure.Operation operation) { this.operation = operation; }
    public String message() {
        return operation == StorageFailure.Operation.READ
            ? "WARNING: Local-storage failure. Unable to properly display information."
            : "WARNING: Local-storage failure. Unable to properly save information.";
    }
}
