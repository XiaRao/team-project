package view;

import interfaceadapter.ViewModelListener;
import interfaceadapter.ViewModelManager;
import interfaceadapter.deletetask.DeleteTaskController;
import interfaceadapter.edittask.EditTaskController;
import interfaceadapter.edittask.EditTaskState;
import interfaceadapter.edittask.EditTaskViewModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import usecase.common.TaskData;

/** Displays editable tasks, their form fields, and task-management actions. */
public final class EditTaskView extends JPanel implements ViewModelListener {
  private final EditTaskViewModel model;
  private final DefaultListModel<TaskData> rows = new DefaultListModel<>();
  private final JList<TaskData> tasks = new JList<>(rows);
  private final TaskForm form;
  private final JTextArea message = Ui.message();
  private final JButton save;
  private final JButton complete;
  private final JButton delete;
  private boolean rendering;

  /** Creates the task-editing screen and its list, form, and actions. */
  public EditTaskView(EditTaskViewModel model, EditTaskController controller,
                      DeleteTaskController deletion, ViewModelManager navigation, Dialogs dialogs) {
    super(new BorderLayout());
    this.model = model;
    tasks.setName("edit.tasks");
    tasks.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    form = new TaskForm("edit", fields -> model.setState(model.getState().withDraft(fields)));
    tasks.addListSelectionListener(event -> {
      if (!rendering && !event.getValueIsAdjusting()) {
        TaskData selected = tasks.getSelectedValue();
        model.setState(model.getState().select(selected == null ? null : selected.taskId));
        model.notifyStateChanged();
      }
    });
    save = Ui.button("edit.save", "Save", () -> {
      EditTaskState state = model.getState();
      if (state.selectedTaskId != null) {
        controller.save(state.selectedTaskId, state.draft);
      }
    });
    complete = Ui.button("edit.complete", "Mark Completed", () -> {
      EditTaskState state = model.getState();
      if (state.selectedTaskId != null) {
        model.setState(state.withDraft(state.draft.withProgress("100")));
        model.notifyStateChanged();
        controller.save(state.selectedTaskId, model.getState().draft);
      }
    });
    delete = Ui.button("edit.delete", "Delete", () -> {
      EditTaskState state = model.getState();
      if (state.selectedTaskId != null && dialogs.confirm(this, "Delete the selected task?")) {
        deletion.delete(state.selectedTaskId);
      }
    });
    JPanel fields = Ui.column("Edit / Manage Tasks", form, message, Ui.row(save, complete, delete,
        Ui.button("edit.cancel", "Cancel / Back", () -> {
          if (dialogs.confirm(this, "Discard unsaved edits and return to My Planner?")) {
            model.setState(new EditTaskState());
            model.notifyStateChanged();
            Ui.go(navigation, ViewModelManager.Screen.BASE);
          }
        })));
    JScrollPane list = new JScrollPane(tasks);
    list.setPreferredSize(new Dimension(280, 400));
    JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, list, new JScrollPane(fields));
    split.setResizeWeight(0.25);
    add(split);
    model.addListener(this);
    stateChanged();
  }

  @Override
  public void stateChanged() {
    rendering = true;
    try {
      EditTaskState state = model.getState();
      rows.clear();
      int selected = -1;
      for (TaskData task : state.tasks) {
        if (state.selectedTaskId != null && task.taskId == state.selectedTaskId) {
          selected = rows.size();
        }
        rows.addElement(task);
      }
      tasks.setSelectedIndex(selected);
      form.render(state.draft);
      boolean hasSelection = state.selectedTaskId != null;
      form.setInputsEnabled(hasSelection);
      save.setEnabled(hasSelection);
      complete.setEnabled(hasSelection);
      delete.setEnabled(hasSelection);
      message.setText(state.error == null ? state.message : state.error.message());
    } finally {
      rendering = false;
    }
  }
}
