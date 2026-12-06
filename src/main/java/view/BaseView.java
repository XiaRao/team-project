package view;

import interfaceadapter.ViewModelListener;
import interfaceadapter.ViewModelManager;
import interfaceadapter.base.BaseState;
import interfaceadapter.base.BaseViewModel;
import interfaceadapter.edittask.EditTaskController;
import interfaceadapter.logoff.LogOffController;
import interfaceadapter.monitoring.MonitoringController;
import java.awt.BorderLayout;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** Displays the authenticated user's planner home screen. */
public final class BaseView extends JPanel implements ViewModelListener {
  private final BaseViewModel model;
  private final JTextArea message = Ui.message();

  /** Creates the base screen and connects its navigation actions. */
  public BaseView(BaseViewModel model, EditTaskController edit, MonitoringController monitoring,
                  LogOffController logout, ViewModelManager navigation, Dialogs dialogs) {
    super(new BorderLayout());
    this.model = model;
    add(Ui.column("My Planner", message,
        Ui.button("base.create", "Create Task",
            () -> Ui.go(navigation, ViewModelManager.Screen.CREATE_TASK)),
        Ui.button("base.manage", "Edit / Manage Tasks", edit::load),
        Ui.button("base.monitoring", "Monitoring View", monitoring::open),
        Ui.button("base.logout", "Log Off", () -> {
          if (dialogs.confirm(this, "Log off?")) {
            logout.logOff();
          }
        })));
    model.addListener(this);
    stateChanged();
  }

  @Override
  public void stateChanged() {
    BaseState state = model.getState();
    message.setText("Account: " + state.username + "\n" + state.message);
  }
}
