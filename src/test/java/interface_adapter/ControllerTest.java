package interface_adapter;

import entity.Country;
import entity.SortingStrategy;
import interface_adapter.create_task.CreateTaskController;
import interface_adapter.delete_task.DeleteTaskController;
import interface_adapter.edit_task.EditTaskController;
import interface_adapter.log_off.LogOffController;
import interface_adapter.login.LoginController;
import interface_adapter.monitoring.MonitoringController;
import interface_adapter.sign_up.SignUpController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.TaskFields;
import use_case.create_task.CreateTaskInputData;
import use_case.delete_task.DeleteTaskInputData;
import use_case.edit_task.EditTaskInputData;
import use_case.log_off.LogOffInputData;
import use_case.login.LoginInputData;
import use_case.monitoring.MonitoringInputData;
import use_case.sign_up.SignUpInputData;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Input-boundary recorders isolate every controller from its interactor and external systems. */
class ControllerTest {
    final List<Runnable> scheduled = new ArrayList<>();

    void runScheduled() {
        List<Runnable> actions = new ArrayList<>(scheduled);
        scheduled.clear();
        actions.forEach(Runnable::run);
    }

    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" student ", "secret"})
    void loginPreservesRawCredentialsAndDefersExecution(String credential) {
        List<LoginInputData> received = new ArrayList<>();
        LoginController controller = new LoginController(received::add, scheduled::add);
        controller.login(credential, credential);
        assertEquals(1, scheduled.size()); assertTrue(received.isEmpty());
        runScheduled();
        assertEquals(1, received.size());
        assertEquals(credential, received.get(0).username);
        assertEquals(credential, received.get(0).password);
    }

    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" student "})
    void signupForwardsCredentialsAndCountryWithoutValidating(String credential) {
        List<SignUpInputData> received = new ArrayList<>();
        SignUpController controller = new SignUpController(received::add, scheduled::add);
        controller.signUp(credential, credential, Country.US);
        controller.signUp("other", "password", null);
        assertEquals(2, scheduled.size()); assertTrue(received.isEmpty());
        runScheduled();
        assertEquals(credential, received.get(0).username);
        assertEquals(credential, received.get(0).password);
        assertEquals(Country.US, received.get(0).country);
        assertEquals("other", received.get(1).username);
        assertNull(received.get(1).country);
        assertNotSame(received.get(0), received.get(1));
    }

    @Test void createCapturesEachDraftInADistinctExecutionWithoutApplyingDefaultsOrValidation() {
        List<CreateTaskInputData> received = new ArrayList<>();
        CreateTaskController controller = new CreateTaskController(received::add, scheduled::add);
        TaskFields first = AdapterTestData.draft("first"), second = TaskFields.empty();
        controller.create(first); controller.create(second); controller.create(null);
        assertEquals(3, scheduled.size()); assertTrue(received.isEmpty());
        runScheduled();
        assertEquals(3, received.size());
        assertSame(first, received.get(0).fields); assertSame(second, received.get(1).fields);
        assertNull(received.get(2).fields); assertNotSame(received.get(0), received.get(1));
    }

    @Test void editLoadAndSaveHaveSeparateTransientInputsAndDoNotRetainAnEarlierDraft() {
        List<EditTaskInputData> received = new ArrayList<>();
        EditTaskController controller = new EditTaskController(received::add, scheduled::add);
        TaskFields first = AdapterTestData.draft("first"), second = AdapterTestData.draft("second");
        controller.save(11, first); controller.load(); controller.save(12, second);
        assertEquals(3, scheduled.size()); assertTrue(received.isEmpty());
        runScheduled();
        assertEquals(EditTaskInputData.Intent.SAVE, received.get(0).intent);
        assertEquals(11, received.get(0).taskId); assertSame(first, received.get(0).fields);
        assertEquals(EditTaskInputData.Intent.LOAD, received.get(1).intent); assertNull(received.get(1).fields);
        assertEquals(EditTaskInputData.Intent.SAVE, received.get(2).intent);
        assertEquals(12, received.get(2).taskId); assertSame(second, received.get(2).fields);
        assertNotSame(received.get(0), received.get(1)); assertNotSame(received.get(0), received.get(2));
    }

    @ParameterizedTest @ValueSource(ints = {1, 27, 0, -1})
    void deletionOnlySchedulesTheSuppliedTaskId(int taskId) {
        List<DeleteTaskInputData> received = new ArrayList<>();
        DeleteTaskController controller = new DeleteTaskController(received::add, scheduled::add);
        controller.delete(taskId); controller.delete(taskId);
        assertEquals(2, scheduled.size()); assertTrue(received.isEmpty());
        runScheduled();
        assertEquals(taskId, received.get(0).taskId); assertEquals(taskId, received.get(1).taskId);
        assertNotSame(received.get(0), received.get(1));
    }

    static Stream<Arguments> choices() {
        return Stream.of(SortingStrategy.values()).flatMap(selection ->
                Stream.of(SortingStrategy.values()).map(ordering -> Arguments.of(selection, ordering)));
    }

    @ParameterizedTest @MethodSource("choices")
    void monitoringUpdateKeepsIndependentChoicesAndOpenAlwaysUsesDefaults(SortingStrategy selection,
                                                                          SortingStrategy ordering) {
        List<MonitoringInputData> received = new ArrayList<>();
        MonitoringController controller = new MonitoringController(received::add, scheduled::add);
        controller.update(selection, ordering); controller.open(); controller.update(ordering, selection);
        assertEquals(3, scheduled.size()); assertTrue(received.isEmpty());
        runScheduled();
        assertEquals(MonitoringInputData.Intent.UPDATE, received.get(0).intent);
        assertEquals(selection, received.get(0).selection); assertEquals(ordering, received.get(0).ordering);
        assertEquals(MonitoringInputData.Intent.OPEN, received.get(1).intent);
        assertEquals(SortingStrategy.BY_DUE_DATE, received.get(1).selection);
        assertEquals(SortingStrategy.BY_DUE_DATE, received.get(1).ordering);
        assertEquals(MonitoringInputData.Intent.UPDATE, received.get(2).intent);
        assertEquals(ordering, received.get(2).selection); assertEquals(selection, received.get(2).ordering);
        assertNotSame(received.get(0), received.get(1)); assertNotSame(received.get(0), received.get(2));
    }

    @Test void logoutSchedulesOneFreshInputForEachConfirmedInvocation() {
        List<LogOffInputData> received = new ArrayList<>();
        LogOffController controller = new LogOffController(received::add, scheduled::add);
        controller.logOff(); controller.logOff();
        assertEquals(2, scheduled.size()); assertTrue(received.isEmpty());
        runScheduled();
        assertEquals(2, received.size()); assertNotSame(received.get(0), received.get(1));
    }
}
