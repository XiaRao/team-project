package interfaceadapter;

/** Receives notification that a view model has published a new state. */
@FunctionalInterface
public interface ViewModelListener {
  /** Responds to a newly published view-model state. */
  void stateChanged();
}
