package interfaceadapter.edittask;

import interfaceadapter.ViewModel;

/** Publishes state for the task-editing screen. */
public final class EditTaskViewModel extends ViewModel<EditTaskState> {
  /** Creates the view model with an empty edit-task state. */
  public EditTaskViewModel() {
    super(new EditTaskState());
  }
}
