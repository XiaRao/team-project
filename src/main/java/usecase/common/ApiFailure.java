package usecase.common;

/**
 * External-service failure, distinct from a local persistence failure.
 */
public final class ApiFailure extends Exception {
  /** Creates an API failure with an explanatory message. */
  public ApiFailure(String message) {
    super(message);
  }

  /** Creates an API failure with an explanatory message and cause. */
  public ApiFailure(String message, Throwable cause) {
    super(message, cause);
  }
}
