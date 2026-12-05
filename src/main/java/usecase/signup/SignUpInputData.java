package usecase.signup;

/** Carries requested account details to the sign-up interactor. */
public final class SignUpInputData {
  public final String username;
  public final String password;
  public final entity.Country country;

  /** Creates an account-registration request. */
  public SignUpInputData(String username, String password, entity.Country country) {
    this.username = username;
    this.password = password;
    this.country = country;
  }
}
