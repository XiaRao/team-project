package interfaceadapter.createtask;

import interfaceadapter.ViewModel;

/** Publishes state for the task-creation screen. */
public final class CreateTaskViewModel extends ViewModel<CreateTaskState> {
  /** Creates the view model with an empty task-creation state. */
  public CreateTaskViewModel() {
    super(new CreateTaskState());
  }
}
