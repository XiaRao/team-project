package usecase.common;

/** Defines presentation of validation and persistence failures. */
public interface FailureOutputBoundary {
  /** Prepares a view for a recoverable business or validation error. */
  void prepareFailView(ErrorOutputData error);

  /** Prepares a view for a local-storage failure. */
  void prepareStorageFailure(StorageFailureOutputData failure);
}
