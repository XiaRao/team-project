package integration_tests.controller_interactor;
import interface_adapter.*;
import entity.*;
import frameworks_drivers.swing.SwingUiDispatcher;
import interface_adapter.base.*;
import interface_adapter.login.*;
import interface_adapter.sign_up.*;
import interface_adapter.create_task.*;
import interface_adapter.edit_task.*;
import interface_adapter.delete_task.*;
import interface_adapter.monitoring.*;
import interface_adapter.log_off.*;
import interface_adapter.welcome.*;
import org.junit.jupiter.api.*;
import use_case.common.*;
import use_case.login.*;
import use_case.sign_up.*;
import use_case.log_off.*;
import use_case.monitoring.*;
import use_case.holiday.HolidayStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;
import static org.junit.jupiter.api.Assertions.*;
class PresentationTest {
    LoginViewModel login; SignUpViewModel signup; BaseViewModel base; CreateTaskViewModel create;
    EditTaskViewModel edit; MonitoringViewModel monitoring; WelcomeViewModel welcome; ViewModelManager navigation;
    List<String> warnings; int navigationEvents;
    @BeforeEach void setup() {
        login=new LoginViewModel(); signup=new SignUpViewModel(); base=new BaseViewModel(); create=new CreateTaskViewModel();
        edit=new EditTaskViewModel(); monitoring=new MonitoringViewModel(); welcome=new WelcomeViewModel(); navigation=new ViewModelManager(); warnings=new ArrayList<>();
        navigation.addListener(new ViewModelManager.Listener() {
            public void stateChanged(){navigationEvents++;} public void warningRaised(String text){warnings.add(text);} public void busyChanged(boolean busy){}
        });
    }
    LogOffPresenter logout() { return new LogOffPresenter(login,signup,base,create,edit,monitoring,welcome,navigation,Runnable::run); }
    @Test void everyPresenterPreservesEveryStateAndNavigationOnStorageFailure() {
        login.setState(new LoginState("typed","secret","",null));
        create.setState(new CreateTaskState(new TaskFields("typed","","invalid","NaN","256",null),"",null));
        navigation.setActiveView(ViewModelManager.Screen.CREATE_TASK);
        List<ViewModel<?>> models=List.of(login,signup,base,create,edit,monitoring,welcome);
        List<Object> states=new ArrayList<>(); models.forEach(model -> states.add(model.getState()));
        models.forEach(model -> model.addListener(() -> fail("Storage warning must not publish a State")));
        FailureOutputBoundary[] presenters={
            new LoginPresenter(login,base,navigation,Runnable::run),new SignUpPresenter(signup,login,navigation,Runnable::run),
            new CreateTaskPresenter(create,navigation,Runnable::run),new EditTaskPresenter(edit,navigation,Runnable::run),
            new DeleteTaskPresenter(edit,navigation,Runnable::run),new MonitoringPresenter(monitoring,navigation,Runnable::run),logout()};
        for(FailureOutputBoundary presenter:presenters) for(StorageFailure.Operation operation:StorageFailure.Operation.values()) {
            presenter.prepareStorageFailure(new StorageFailureOutputData(operation));
            for(int i=0;i<models.size();i++) assertSame(states.get(i),models.get(i).getState());
            assertEquals(ViewModelManager.Screen.CREATE_TASK,navigation.getActiveView());
        }
        assertEquals(0,navigationEvents); assertEquals(14,warnings.size());
        assertEquals("WARNING: Local-storage failure. Unable to properly display information.",warnings.get(0));
        assertEquals("WARNING: Local-storage failure. Unable to properly save information.",warnings.get(1));
    }
    @Test void businessErrorsRetainDraftInputsAndPublishNewStates() {
        LoginState previous=new LoginState("typed","secret","",null); login.setState(previous);
        new LoginPresenter(login,base,navigation,Runnable::run).prepareFailView(new ErrorOutputData("Invalid username or password."));
        assertNotSame(previous,login.getState()); assertEquals("typed",login.getState().username); assertEquals("secret",login.getState().password);
        TaskFields fields=new TaskFields("task","", "bad", "NaN","1.5",null); create.setState(new CreateTaskState(fields,"",null));
        new CreateTaskPresenter(create,navigation,Runnable::run).prepareFailView(new ErrorOutputData(Map.of("deadline","Invalid deadline")));
        assertSame(fields,create.getState().draft); assertTrue(create.getState().error.fieldErrors.containsKey("deadline"));
    }
    @Test void successfulSignupClearsDraftAndOpensRealLoginWithEmptyCredentials() {
        signup.setState(new SignUpState("typed","secret",Country.US,null));
        new SignUpPresenter(signup,login,navigation,Runnable::run).prepareSuccessView(new SignUpOutputData(1,"typed","Created"));
        assertEquals("",signup.getState().username); assertEquals("",login.getState().username); assertEquals("",login.getState().password);
        assertEquals("Created",login.getState().message); assertEquals(ViewModelManager.Screen.LOGIN,navigation.getActiveView());
    }
    @Test void successfulLoginPublishesBaseAndClearsCredentials() {
        login.setState(new LoginState("typed","secret","",null));
        new LoginPresenter(login,base,navigation,Runnable::run).prepareSuccessView(new LoginOutputData(7,"typed","Logged in"));
        assertEquals(7,base.getState().userId); assertEquals("",login.getState().password); assertEquals(ViewModelManager.Screen.BASE,navigation.getActiveView());
    }
    TaskData task() {
        return TaskData.from(new StudentTaskFactory(1,1).createStudentTask("Task","",LocalDate.now().plusDays(3)));
    }
    @Test void monitoringFormatsNumbersAndNavigatesBeforeHolidayWarningOnEveryRequest() {
        MonitoringTaskData row=new MonitoringTaskData(task(),MonitoringTaskData.WorkloadKind.FINITE,new BigDecimal("2.0"),HolidayStatus.UNKNOWN);
        navigation.addListener(new ViewModelManager.Listener() {
            public void stateChanged(){} public void busyChanged(boolean busy){}
            public void warningRaised(String message){assertEquals(ViewModelManager.Screen.MONITORING,navigation.getActiveView());}
        });
        MonitoringPresenter presenter=new MonitoringPresenter(monitoring,navigation,Runnable::run);
        MonitoringInputData open=new MonitoringInputData(SortingStrategy.BY_DUE_DATE,SortingStrategy.BY_DUE_DATE,MonitoringInputData.Intent.OPEN);
        presenter.prepareSuccessView(new MonitoringOutputData(List.of(row),open,"Comment",true));
        assertEquals("2.0",monitoring.getState().rows.get(0).suggestedHours); assertEquals(HolidayStatus.UNKNOWN,monitoring.getState().rows.get(0).holidayStatus);
        MonitoringInputData update=new MonitoringInputData(SortingStrategy.BY_DIFFICULTY_LEVEL,SortingStrategy.BY_DUE_DATE,MonitoringInputData.Intent.UPDATE);
        presenter.prepareSuccessView(new MonitoringOutputData(List.of(row),update,"Updated",true));
        assertEquals(1,navigationEvents); assertEquals(List.of("Unable to Retrieve Holiday Data.","Unable to Retrieve Holiday Data."),warnings);
    }
    @Test void monitoringPresentsUrgentAndOverdueLabelsWithoutFiniteValues() {
        MonitoringPresenter presenter=new MonitoringPresenter(monitoring,navigation,Runnable::run);
        MonitoringInputData input=new MonitoringInputData(SortingStrategy.BY_DUE_DATE,SortingStrategy.BY_DUE_DATE,MonitoringInputData.Intent.OPEN);
        presenter.prepareSuccessView(new MonitoringOutputData(List.of(
            new MonitoringTaskData(task(),MonitoringTaskData.WorkloadKind.OVERDUE,null,HolidayStatus.NOT_HOLIDAY),
            new MonitoringTaskData(task(),MonitoringTaskData.WorkloadKind.URGENT,null,HolidayStatus.HOLIDAY)),input,"",false));
        assertEquals("OVERDUE",monitoring.getState().rows.get(0).suggestedHours); assertTrue(monitoring.getState().rows.get(0).overdue);
        assertEquals("URGENT",monitoring.getState().rows.get(1).suggestedHours);
    }
    @Test void logoutClearsAccountDraftsTaskRowsCredentialsAndAiBeforeWelcome() {
        login.setState(new LoginState("old","secret","",null)); signup.setState(new SignUpState("old","secret",Country.US,null));
        base.setState(new BaseState(1,"old","")); create.setState(new CreateTaskState(task().fields(),"",null));
        edit.setState(new EditTaskState(List.of(task()),1,task().fields(),"",null));
        monitoring.setState(new MonitoringState(List.of(new MonitoringRow(task(),"2.0",false,HolidayStatus.HOLIDAY)),SortingStrategy.BY_DUE_DATE,SortingStrategy.BY_DUE_DATE,"Old AI"));
        logout().prepareSuccessView(new LogOffOutputData("You are now logged off."));
        assertEquals("",login.getState().password); assertEquals("",signup.getState().password); assertEquals(0,base.getState().userId);
        assertEquals("",create.getState().draft.title); assertTrue(edit.getState().tasks.isEmpty()); assertNull(edit.getState().selectedTaskId);
        assertTrue(monitoring.getState().rows.isEmpty()); assertEquals("",monitoring.getState().comment);
        assertEquals(ViewModelManager.Screen.WELCOME,navigation.getActiveView()); assertEquals("You are now logged off.",welcome.getState().message);
    }
    @Test void presenterPublicationFromWorkerRunsObserversOnTheEdt() {
        AtomicBoolean observed=new AtomicBoolean();
        create.addListener(() -> {assertTrue(SwingUtilities.isEventDispatchThread()); observed.set(true);});
        new CreateTaskPresenter(create,navigation,new SwingUiDispatcher()).prepareFailView(new ErrorOutputData("Invalid"));
        assertTrue(observed.get());
    }
    @Test void controllerCreatesDistinctTransientInputsBeforeSchedulingExecution() {
        List<Runnable> pending=new ArrayList<>(); List<LoginInputData> received=new ArrayList<>();
        LoginController controller=new LoginController(received::add,pending::add);
        controller.login("first","one"); controller.login("second","two"); assertTrue(received.isEmpty());
        pending.forEach(Runnable::run); assertEquals("first",received.get(0).username); assertEquals("second",received.get(1).username); assertNotSame(received.get(0),received.get(1));
    }
}
