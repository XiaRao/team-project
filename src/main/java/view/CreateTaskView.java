package view;

import interfaceadapter.ViewModelListener;
import interfaceadapter.ViewModelManager;
import interfaceadapter.createtask.CreateTaskController;
import interfaceadapter.createtask.CreateTaskState;
import interfaceadapter.createtask.CreateTaskViewModel;
import java.awt.BorderLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** Displays the form used to create an academic task. */
public final class CreateTaskView extends JPanel implements ViewModelListener {
  private final CreateTaskViewModel model;
  private final TaskForm form;
  private final JTextArea message = Ui.message();

  /** Creates the task-creation screen and its actions. */
  public CreateTaskView(CreateTaskViewModel model, CreateTaskController controller,
                        ViewModelManager navigation, Dialogs dialogs) {
    super(new BorderLayout());
    this.model = model;
    form = new TaskForm("create", fields -> model.setState(model.getState().withDraft(fields)));
    add(Ui.column("Create Task",
        new JLabel("Blank estimates use 10 hours; blank progress uses 0%."), form, message, Ui.row(
        Ui.button("create.submit", "Create", () -> controller.create(model.getState().draft)),
        Ui.button("create.cancel", "Cancel / Back", () -> {
          if (dialogs.confirm(this, "Discard this draft and return to My Planner?")) {
            model.setState(new CreateTaskState());
            model.notifyStateChanged();
            Ui.go(navigation, ViewModelManager.Screen.BASE);
          }
        }))));
    model.addListener(this);
    stateChanged();
  }

  @Override
  public void stateChanged() {
    CreateTaskState state = model.getState();
    form.render(state.draft);
    message.setText(state.error == null ? state.message : state.error.message());
  }
}
