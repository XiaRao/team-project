package use_case.common;
public interface FailureOutputBoundary {
    void prepareFailView(ErrorOutputData error);
    void prepareStorageFailure(StorageFailureOutputData failure);
}
