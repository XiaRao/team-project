package interface_adapter.base;
import interface_adapter.ViewModel;
public final class BaseViewModel extends ViewModel<BaseState> {
    public BaseViewModel() { super(new BaseState()); }
}
