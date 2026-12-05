package usecase.signup;

/** Carries the new account identity and confirmation to the sign-up presenter. */
public final class SignUpOutputData {
  public final int userId;
  public final String username;
  public final String confirmation;

  /** Creates successful account-registration output. */
  public SignUpOutputData(int userId, String username, String confirmation) {
    this.userId = userId;
    this.username = username;
    this.confirmation = confirmation;
  }
}
