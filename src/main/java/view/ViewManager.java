package view;
import interface_adapter.ViewModelManager;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
public final class ViewManager extends JPanel implements ViewModelManager.Listener {
    private final CardLayout cards = new CardLayout();
    private final ViewModelManager navigation;
    private final Dialogs dialogs;
    private boolean busy;
    private JPanel glass;
    private Component previousFocus;
    public ViewManager(ViewModelManager navigation, Dialogs dialogs) {
        this.navigation = navigation; this.dialogs = dialogs; setLayout(cards); navigation.addListener(this);
    }
    public void register(ViewModelManager.Screen screen, JPanel view) { add(view, screen.name()); }
    public boolean isBusy() { return busy; }
    public void attach(JFrame frame) {
        glass = new JPanel(); glass.setOpaque(false); glass.addMouseListener(new MouseAdapter() { });
        glass.addMouseMotionListener(new MouseMotionAdapter() { }); glass.addMouseWheelListener(event -> event.consume());
        frame.setGlassPane(glass);
        KeyEventDispatcher keyBlocker = event -> busy && SwingUtilities.getWindowAncestor(event.getComponent()) == frame;
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyBlocker);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) { KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyBlocker); }
        });
    }
    @Override public void stateChanged() { cards.show(this, navigation.getActiveView().name()); }
    @Override public void warningRaised(String message) { dialogs.warning(this, message); }
    @Override public void busyChanged(boolean busy) {
        this.busy = busy;
        if (glass != null) {
            if (busy) previousFocus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            glass.setVisible(busy);
            if (!busy && previousFocus != null && previousFocus.isShowing()) previousFocus.requestFocusInWindow();
        }
    }
}
