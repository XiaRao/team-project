package interfaceadapter.signup;

import interfaceadapter.ViewModel;

/** Publishes state for the account-registration screen. */
public final class SignUpViewModel extends ViewModel<SignUpState> {
  /** Creates the view model with an empty sign-up state. */
  public SignUpViewModel() {
    super(new SignUpState());
  }
}
