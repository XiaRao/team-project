package view;

import interfaceadapter.ViewModelManager;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** Switches registered Swing views and manages the busy-state glass pane. */
public final class ViewManager extends JPanel implements ViewModelManager.Listener {
  private final CardLayout cards = new CardLayout();
  private final ViewModelManager navigation;
  private final Dialogs dialogs;
  private boolean busy;
  private JPanel glass;
  private Component previousFocus;

  /** Creates the view manager and registers it for navigation events. */
  public ViewManager(ViewModelManager navigation, Dialogs dialogs) {
    this.navigation = navigation;
    this.dialogs = dialogs;
    setLayout(cards);
    navigation.addListener(this);
  }

  /** Registers a view under the supplied application screen. */
  public void register(ViewModelManager.Screen screen, JPanel view) {
    add(view, screen.name());
  }

  public boolean isBusy() {
    return busy;
  }

  /** Attaches busy-state input blocking to the main application frame. */
  public void attach(JFrame frame) {
    glass = new JPanel();
    glass.setOpaque(false);
    glass.addMouseListener(new MouseAdapter() {
    });
    glass.addMouseMotionListener(new MouseMotionAdapter() {
    });
    glass.addMouseWheelListener(event -> event.consume());
    frame.setGlassPane(glass);
    KeyEventDispatcher keyBlocker = event -> busy
        && SwingUtilities.getWindowAncestor(event.getComponent()) == frame;
    KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyBlocker);
    frame.addWindowListener(new WindowAdapter() {
      @Override
      public void windowClosed(WindowEvent event) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyBlocker);
      }
    });
  }

  @Override
  public void stateChanged() {
    cards.show(this, navigation.getActiveView().name());
  }

  @Override
  public void warningRaised(String message) {
    dialogs.warning(this, message);
  }

  @Override
  public void busyChanged(boolean busy) {
    this.busy = busy;
    if (glass != null) {
      if (busy) {
        previousFocus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
      }
      glass.setVisible(busy);
      if (!busy && previousFocus != null && previousFocus.isShowing()) {
        previousFocus.requestFocusInWindow();
      }
    }
  }
}
