package interface_adapter.welcome;
import interface_adapter.ViewModel;
public final class WelcomeViewModel extends ViewModel<WelcomeState> {
    public WelcomeViewModel() { super(new WelcomeState()); }
}
