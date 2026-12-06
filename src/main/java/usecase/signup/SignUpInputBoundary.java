package usecase.signup;

/** Defines the input boundary for registering a new account. */
public interface SignUpInputBoundary {
  /** Executes an account-registration request. */
  void execute(SignUpInputData input);
}
