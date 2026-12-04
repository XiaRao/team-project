package interface_adapter;

import entity.Country;
import entity.SortingStrategy;
import interface_adapter.base.*;
import interface_adapter.create_task.*;
import interface_adapter.edit_task.*;
import interface_adapter.login.*;
import interface_adapter.monitoring.*;
import interface_adapter.sign_up.*;
import interface_adapter.welcome.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static interface_adapter.AdapterTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class ViewModelTest {
    static Stream<Arguments> models() {
        return Stream.of(
                Arguments.of(new LoginViewModel(), new LoginState("typed", "secret", "", null)),
                Arguments.of(new SignUpViewModel(), new SignUpState("typed", "secret", Country.US, null)),
                Arguments.of(new BaseViewModel(), new BaseState(7, "student", "Logged in")),
                Arguments.of(new CreateTaskViewModel(), new CreateTaskState(draft("Typed"), "", null)),
                Arguments.of(new EditTaskViewModel(), new EditTaskState(List.of(task(1, "Task")), null, draft("Typed"), "", null)),
                Arguments.of(new MonitoringViewModel(), new MonitoringState(List.of(), SortingStrategy.BY_DIFFICULTY_LEVEL,
                        SortingStrategy.BY_DUE_DATE, "Advice")),
                Arguments.of(new WelcomeViewModel(), new WelcomeState("Logged off")));
    }

    @ParameterizedTest @MethodSource("models")
    <S> void settingStateDoesNotNotifyAndExplicitPublicationMakesTheNewStateVisibleToEveryListener(ViewModel<S> model,
                                                                                                  S replacement) {
        S initial = model.getState();
        List<S> first = new ArrayList<>(), second = new ArrayList<>();
        model.addListener(() -> first.add(model.getState()));
        model.addListener(() -> second.add(model.getState()));
        model.setState(replacement);
        assertNotSame(initial, model.getState()); assertSame(replacement, model.getState());
        assertTrue(first.isEmpty()); assertTrue(second.isEmpty());
        model.notifyStateChanged();
        assertEquals(List.of(replacement), first); assertEquals(List.of(replacement), second);
        model.notifyStateChanged();
        assertEquals(2, first.size()); assertEquals(2, second.size());
        assertSame(replacement, first.get(1));
    }

    @Test void everyConcreteViewModelStartsWithClearedAccountAndFormState() {
        LoginState login = new LoginViewModel().getState();
        assertEquals("", login.username); assertEquals("", login.password); assertEquals("", login.message); assertNull(login.error);
        SignUpState signup = new SignUpViewModel().getState();
        assertEquals("", signup.username); assertEquals("", signup.password); assertEquals(Country.CA, signup.country); assertNull(signup.error);
        BaseState base = new BaseViewModel().getState();
        assertEquals(0, base.userId); assertEquals("", base.username); assertEquals("", base.message);
        CreateTaskState create = new CreateTaskViewModel().getState();
        assertEmptyDraft(create.draft); assertEquals("", create.message); assertNull(create.error);
        EditTaskState edit = new EditTaskViewModel().getState();
        assertTrue(edit.tasks.isEmpty()); assertNull(edit.selectedTaskId); assertEmptyDraft(edit.draft);
        assertEquals("", edit.message); assertNull(edit.error);
        MonitoringState monitoring = new MonitoringViewModel().getState();
        assertTrue(monitoring.rows.isEmpty()); assertEquals("", monitoring.comment);
        assertEquals(SortingStrategy.BY_DUE_DATE, monitoring.selection); assertEquals(SortingStrategy.BY_DUE_DATE, monitoring.ordering);
        assertEquals("", new WelcomeViewModel().getState().message);
    }

    @Test void separateModelsDoNotShareAccountStateOrListeners() {
        LoginViewModel first = new LoginViewModel(), second = new LoginViewModel();
        LoginState untouched = second.getState();
        assertNotSame(first.getState(), untouched);
        List<String> notifications = new ArrayList<>();
        first.addListener(() -> notifications.add("first")); second.addListener(() -> notifications.add("second"));
        first.setState(new LoginState("student", "secret", "", null)); first.notifyStateChanged();
        assertSame(untouched, second.getState()); assertEquals("", second.getState().username);
        assertEquals(List.of("first"), notifications);
    }

    @Test void listenerRegistrationDuringNotificationDoesNotChangeTheCurrentDelivery() {
        ViewModel<String> model = new ViewModel<>("state");
        List<String> calls = new ArrayList<>();
        model.addListener(() -> {
            calls.add("first");
            model.addListener(() -> calls.add("later"));
        });
        model.notifyStateChanged(); assertEquals(List.of("first"), calls);
        model.notifyStateChanged(); assertEquals(List.of("first", "first", "later"), calls);
    }
}
