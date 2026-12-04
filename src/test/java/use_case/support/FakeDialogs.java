package use_case.support;
import view.Dialogs;
import java.awt.Component;
import java.util.*;
public final class FakeDialogs implements Dialogs {
    public boolean answer = true;
    public int confirmations;
    public final List<String> warnings = new ArrayList<>();
    @Override public boolean confirm(Component parent, String message) { confirmations++; return answer; }
    @Override public void warning(Component parent, String message) { warnings.add(message); }
}
