package frameworks_drivers;

import frameworks_drivers.swing.SwingDialogs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

import javax.swing.JOptionPane;
import java.awt.Component;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** JOptionPane is mocked: no native dialog or display server is used. */
class SwingDialogsTest {
    @ParameterizedTest @ValueSource(ints = {JOptionPane.YES_OPTION, JOptionPane.NO_OPTION, JOptionPane.CLOSED_OPTION})
    void confirmationAcceptsOnlyYesAndForwardsTheParentMessageAndOptions(int answer) {
        Component parent = mock(Component.class);
        try (MockedStatic<JOptionPane> dialogs = mockStatic(JOptionPane.class)) {
            dialogs.when(() -> JOptionPane.showConfirmDialog(parent, "Delete?", "Please confirm",
                    JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE)).thenReturn(answer);
            assertEquals(answer == JOptionPane.YES_OPTION, new SwingDialogs().confirm(parent, "Delete?"));
            dialogs.verify(() -> JOptionPane.showConfirmDialog(parent, "Delete?", "Please confirm",
                    JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE), times(1));
            dialogs.verifyNoMoreInteractions();
        }
    }

    @Test void warningForwardsTheExactTextAndUsesAWarningDialogWithoutAConfirmation() {
        try (MockedStatic<JOptionPane> dialogs = mockStatic(JOptionPane.class)) {
            new SwingDialogs().warning(null, "Unable to Retrieve Holiday Data.");
            dialogs.verify(() -> JOptionPane.showMessageDialog(null, "Unable to Retrieve Holiday Data.",
                    "Student Task Planner", JOptionPane.WARNING_MESSAGE), times(1));
            dialogs.verifyNoMoreInteractions();
        }
    }
}
