package usecase.login;

/** Defines the input boundary for authenticating a user. */
public interface LoginInputBoundary {
  /** Executes an authentication request. */
  void execute(LoginInputData input);
}
