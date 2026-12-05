package view;

import interfaceadapter.ViewModelManager;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

final class Ui {
  private Ui() {
  }

  static JPanel column(String title, Component... components) {
    JPanel panel = new JPanel();
    panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
    panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    JLabel heading = new JLabel(title);
    heading.setFont(heading.getFont().deriveFont(Font.BOLD, 22f));
    panel.add(heading);
    panel.add(Box.createVerticalStrut(16));
    heading.setAlignmentX(Component.LEFT_ALIGNMENT);
    for (Component component : components) {
      if (component instanceof JComponent) {
        JComponent child = (JComponent) component;
        child.setAlignmentX(Component.LEFT_ALIGNMENT);
        child.setMaximumSize(new Dimension(Integer.MAX_VALUE, child.getPreferredSize().height));
      }
      panel.add(component);
      panel.add(Box.createVerticalStrut(8));
    }
    panel.add(Box.createVerticalGlue());
    return panel;
  }

  static JButton button(String name, String label, Runnable action) {
    JButton button = new JButton(label);
    button.setName(name);
    button.addActionListener(event -> action.run());
    return button;
  }

  static JTextArea message() {
    JTextArea text = new JTextArea(6, 40);
    text.setEditable(false);
    text.setLineWrap(true);
    text.setWrapStyleWord(true);
    text.setOpaque(false);
    return text;
  }

  static void onText(JTextComponent component, Runnable changed) {
    component.getDocument().addDocumentListener(new DocumentListener() {
      @Override
      public void insertUpdate(DocumentEvent event) {
        changed.run();
      }

      @Override
      public void removeUpdate(DocumentEvent event) {
        changed.run();
      }

      @Override
      public void changedUpdate(DocumentEvent event) {
        changed.run();
      }
    });
  }

  static void go(ViewModelManager navigation, ViewModelManager.Screen screen) {
    navigation.setActiveView(screen);
    navigation.notifyStateChanged();
  }

  static JPanel row(Component... components) {
    JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
    for (Component c : components) {
      panel.add(c);
    }
    return panel;
  }
}
