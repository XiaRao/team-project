package support;
import use_case.common.*;
import use_case.login.*;
import use_case.sign_up.*;
import use_case.create_task.*;
import use_case.edit_task.*;
import use_case.delete_task.*;
import use_case.log_off.*;
import use_case.monitoring.*;
public final class OutputRecorder implements LoginOutputBoundary, SignUpOutputBoundary, CreateTaskOutputBoundary,
        EditTaskOutputBoundary, DeleteTaskOutputBoundary, LogOffOutputBoundary, MonitoringOutputBoundary {
    public LoginOutputData login; public SignUpOutputData signup; public CreateTaskOutputData create;
    public EditTaskOutputData edit; public EditTaskListOutputData list; public DeleteTaskOutputData deletion;
    public LogOffOutputData logout; public MonitoringOutputData monitoring;
    public ErrorOutputData error; public StorageFailureOutputData storage;
    public int successes, failures, storageFailures;
    public Runnable onSuccess = () -> { };
    public Runnable onFailure = () -> { };
    @Override public void prepareSuccessView(LoginOutputData value) { onSuccess.run(); login = value; successes++; }
    @Override public void prepareSuccessView(SignUpOutputData value) { onSuccess.run(); signup = value; successes++; }
    @Override public void prepareSuccessView(CreateTaskOutputData value) { onSuccess.run(); create = value; successes++; }
    @Override public void prepareSuccessView(EditTaskOutputData value) { onSuccess.run(); edit = value; successes++; }
    @Override public void prepareTaskList(EditTaskListOutputData value) { onSuccess.run(); list = value; successes++; }
    @Override public void prepareSuccessView(DeleteTaskOutputData value) { onSuccess.run(); deletion = value; successes++; }
    @Override public void prepareSuccessView(LogOffOutputData value) { onSuccess.run(); logout = value; successes++; }
    @Override public void prepareSuccessView(MonitoringOutputData value) { onSuccess.run(); monitoring = value; successes++; }
    @Override public void prepareFailView(ErrorOutputData value) { onFailure.run(); error = value; failures++; }
    @Override public void prepareStorageFailure(StorageFailureOutputData value) { onFailure.run(); storage = value; storageFailures++; }
}
