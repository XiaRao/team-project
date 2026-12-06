package interfaceadapter.welcome;

import interfaceadapter.ViewModel;

/** Publishes state for the welcome screen. */
public final class WelcomeViewModel extends ViewModel<WelcomeState> {
  /** Creates the view model with an empty welcome state. */
  public WelcomeViewModel() {
    super(new WelcomeState());
  }
}
