package view;

import entity.SortingStrategy;
import interfaceadapter.ViewModelListener;
import interfaceadapter.ViewModelManager;
import interfaceadapter.monitoring.MonitoringController;
import interfaceadapter.monitoring.MonitoringRow;
import interfaceadapter.monitoring.MonitoringState;
import interfaceadapter.monitoring.MonitoringViewModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import usecase.holiday.HolidayStatus;

/** Displays prioritized tasks, holiday warnings, and AI study advice. */
public final class MonitoringView extends JPanel implements ViewModelListener {
  private final MonitoringViewModel model;
  private final MonitoringController controller;
  private final JComboBox<SortingStrategy> selection = new JComboBox<>(SortingStrategy.values());
  private final JComboBox<SortingStrategy> ordering = new JComboBox<>(SortingStrategy.values());
  private final DefaultTableModel table = new DefaultTableModel(
      new String[]{"Title", "Description", "Deadline", "Estimated hours", "Progress", "Difficulty",
          "Suggested hours/day", "Warnings"}, 0) {
    @Override
    public boolean isCellEditable(int row, int column) {
      return false;
    }
  };
  private final JTextArea comment = new JTextArea(6, 70);
  private boolean rendering;

  /** Creates the monitoring screen and its selection controls. */
  public MonitoringView(MonitoringViewModel model, MonitoringController controller,
                        ViewModelManager navigation) {
    super(new BorderLayout(8, 8));
    this.model = model;
    this.controller = controller;
    setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
    selection.setName("monitoring.selection");
    ordering.setName("monitoring.ordering");
    selection.addActionListener(event -> changeChoices());
    ordering.addActionListener(event -> changeChoices());
    JPanel presets = new JPanel(new FlowLayout(FlowLayout.LEFT));
    for (SortingStrategy strategy : SortingStrategy.values()) {
      presets.add(Ui.button("monitoring." + strategy.name(), strategy.getDisplayName(), () -> {
        model.setState(model.getState().withChoices(strategy, strategy));
        model.notifyStateChanged();
        controller.update(strategy, strategy);
      }));
    }
    JPanel controls = new JPanel(new GridLayout(0, 1));
    controls.add(Ui.row(new JLabel("Select upcoming tasks by"), selection));
    controls.add(Ui.row(new JLabel("Order selected tasks by"), ordering));
    controls.add(presets);
    JTable tasks = new JTable(table) {
      @Override
      public String getToolTipText(MouseEvent event) {
        int row = rowAtPoint(event.getPoint());
        int column = columnAtPoint(event.getPoint());
        return row < 0 || column < 0 ? null : String.valueOf(getValueAt(row, column));
      }
    };
    tasks.setName("monitoring.tasks");
    tasks.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    for (int index = 0; index < table.getColumnCount(); index++) {
      tasks.getColumnModel().getColumn(index).setPreferredWidth(
          index == 0 || index == 1 || index == 7 ? 240 : 130);
    }
    comment.setName("monitoring.comment");
    comment.setEditable(false);
    comment.setLineWrap(true);
    comment.setWrapStyleWord(true);
    JPanel footer = new JPanel(new BorderLayout());
    footer.add(new JLabel("AI study advice"), BorderLayout.NORTH);
    footer.add(new JScrollPane(comment));
    footer.add(Ui.button("monitoring.back", "Back to My Planner",
        () -> Ui.go(navigation, ViewModelManager.Screen.BASE)), BorderLayout.SOUTH);
    JScrollPane taskScroll = new JScrollPane(tasks);
    taskScroll.setColumnHeaderView(tasks.getTableHeader());
    add(controls, BorderLayout.NORTH);
    add(taskScroll, BorderLayout.CENTER);
    add(footer, BorderLayout.SOUTH);
    model.addListener(this);
    stateChanged();
  }

  private void changeChoices() {
    if (rendering) {
      return;
    }
    SortingStrategy select = (SortingStrategy) selection.getSelectedItem();
    SortingStrategy order = (SortingStrategy) ordering.getSelectedItem();
    model.setState(model.getState().withChoices(select, order));
    controller.update(select, order);
  }

  @Override
  public void stateChanged() {
    rendering = true;
    try {
      MonitoringState state = model.getState();
      selection.setSelectedItem(state.selection);
      ordering.setSelectedItem(state.ordering);
      table.setRowCount(0);
      for (MonitoringRow row : state.rows) {
        List<String> warnings = new ArrayList<>();
        if (row.overdue) {
          warnings.add("OVERDUE");
        }
        if (row.holidayStatus == HolidayStatus.HOLIDAY) {
          warnings.add("Public holiday");
        }
        if (row.holidayStatus == HolidayStatus.UNKNOWN) {
          warnings.add("Holiday data unavailable");
        }
        table.addRow(new Object[]{row.task.title, row.task.description, row.task.deadline,
            row.task.estimatedHours, row.task.progress + "%", row.task.difficulty.getDisplayName(),
            row.suggestedHours, String.join("; ", warnings)});
      }
      comment.setText(state.comment);
      comment.setCaretPosition(0);
    } finally {
      rendering = false;
    }
  }
}
