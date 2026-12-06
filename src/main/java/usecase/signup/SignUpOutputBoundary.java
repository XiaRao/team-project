package usecase.signup;

import usecase.common.FailureOutputBoundary;

/** Defines successful output for the account-registration use case. */
public interface SignUpOutputBoundary extends FailureOutputBoundary {
  /** Prepares the view after an account is created. */
  void prepareSuccessView(SignUpOutputData output);
}
