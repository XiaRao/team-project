package view;

import java.awt.Component;

/** Defines confirmation and warning dialogs used by Swing views. */
public interface Dialogs {
  /** Shows a confirmation request and returns the user's choice. */
  boolean confirm(Component parent, String message);

  /** Shows a warning message. */
  void warning(Component parent, String message);
}
