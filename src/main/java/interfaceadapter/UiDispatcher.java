package interfaceadapter;

/** Schedules a state publication on the user-interface thread. */
@FunctionalInterface
public interface UiDispatcher {
  /**
   * Dispatches a state publication.
   *
   * @param publication work that publishes view state
   */
  void dispatch(Runnable publication);
}
