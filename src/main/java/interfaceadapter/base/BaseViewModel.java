package interfaceadapter.base;

import interfaceadapter.ViewModel;

/** Publishes state for the authenticated user's base screen. */
public final class BaseViewModel extends ViewModel<BaseState> {
  /** Creates the base view model with an empty state. */
  public BaseViewModel() {
    super(new BaseState());
  }
}
