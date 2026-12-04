package view;
import entity.DifficultyLevel;
import use_case.common.TaskFields;
import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.util.function.Consumer;
/** Reusable Swing fields; has no use-case or persistence responsibilities. */
public final class TaskForm extends JPanel {
    private final JTextField title = new JTextField(30), deadline = new JTextField(16), hours = new JTextField(12), progress = new JTextField(12);
    private final JTextArea description = new JTextArea(4, 30);
    private final JComboBox<DifficultyLevel> difficulty = new JComboBox<>(DifficultyLevel.values());
    private boolean rendering;
    public TaskForm(String prefix, Consumer<TaskFields> changed) {
        super(new GridBagLayout());
        title.setName(prefix + ".title"); description.setName(prefix + ".description"); deadline.setName(prefix + ".deadline");
        hours.setName(prefix + ".hours"); progress.setName(prefix + ".progress"); difficulty.setName(prefix + ".difficulty");
        description.setLineWrap(true); description.setWrapStyleWord(true);
        String[] labels = {"Title", "Description", "Deadline (YYYY-MM-DD)", "Estimated total hours", "Progress (integer 0–100)", "Difficulty"};
        Component[] components = {title, new JScrollPane(description), deadline, hours, progress, difficulty};
        for (int index = 0; index < labels.length; index++) {
            GridBagConstraints c = new GridBagConstraints(); c.insets = new Insets(4,4,4,4); c.anchor = GridBagConstraints.WEST;
            c.gridx = 0; c.gridy = index; add(new JLabel(labels[index]), c);
            c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL; add(components[index], c);
        }
        for (JTextComponent component : new JTextComponent[]{title, description, deadline, hours, progress})
            Ui.onText(component, () -> { if (!rendering) changed.accept(fields()); });
        difficulty.addActionListener(event -> { if (!rendering) changed.accept(fields()); });
    }
    private TaskFields fields() { return new TaskFields(title.getText(), description.getText(), deadline.getText(), hours.getText(), progress.getText(), (DifficultyLevel) difficulty.getSelectedItem()); }
    public void render(TaskFields fields) {
        rendering = true;
        try {
            title.setText(fields.title); description.setText(fields.description); deadline.setText(fields.deadline);
            hours.setText(fields.estimatedHours); progress.setText(fields.progress);
            difficulty.setSelectedItem(fields.difficulty == null ? DifficultyLevel.AVERAGE : fields.difficulty);
        } finally { rendering = false; }
    }
    public void setInputsEnabled(boolean enabled) {
        for (JComponent component : new JComponent[]{title, description, deadline, hours, progress, difficulty}) component.setEnabled(enabled);
    }
}
