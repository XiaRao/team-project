package usecase.login;

import usecase.common.FailureOutputBoundary;

/** Defines successful output for the authentication use case. */
public interface LoginOutputBoundary extends FailureOutputBoundary {
  /** Prepares the view after authentication succeeds. */
  void prepareSuccessView(LoginOutputData output);
}
