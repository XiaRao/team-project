package interfaceadapter.signup;

import entity.Country;
import usecase.common.ErrorOutputData;

/** Represents the registration draft and validation result shown on the sign-up screen. */
public final class SignUpState {
  public final String username;
  public final String password;
  public final Country country;
  public final ErrorOutputData error;

  /** Creates the initial registration state with Canada's default country choice. */
  public SignUpState() {
    this("", "", Country.CA, null);
  }

  /**
   * Creates a sign-up screen state.
   *
   * @param username username draft
   * @param password password draft
   * @param country selected country
   * @param error registration error, if present
   */
  public SignUpState(String username, String password, Country country, ErrorOutputData error) {
    this.username = username;
    this.password = password;
    this.country = country;
    this.error = error;
  }

  /**
   * Returns this state with replacement registration inputs.
   *
   * @param username replacement username
   * @param password replacement password
   * @param country replacement country
   * @return state containing the replacement draft
   */
  public SignUpState withDraft(String username, String password, Country country) {
    return new SignUpState(username, password, country, error);
  }

  /**
   * Returns this state with a registration error.
   *
   * @param error error to display
   * @return state containing the error
   */
  public SignUpState withError(ErrorOutputData error) {
    return new SignUpState(username, password, country, error);
  }
}
