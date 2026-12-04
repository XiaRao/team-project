package use_case.support;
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
    public int successes;
    public Runnable onFailure = () -> { };
    @Override public void prepareSuccessView(LoginOutputData value) { login = value; successes++; }
    @Override public void prepareSuccessView(SignUpOutputData value) { signup = value; successes++; }
    @Override public void prepareSuccessView(CreateTaskOutputData value) { create = value; successes++; }
    @Override public void prepareSuccessView(EditTaskOutputData value) { edit = value; successes++; }
    @Override public void prepareTaskList(EditTaskListOutputData value) { list = value; successes++; }
    @Override public void prepareSuccessView(DeleteTaskOutputData value) { deletion = value; successes++; }
    @Override public void prepareSuccessView(LogOffOutputData value) { logout = value; successes++; }
    @Override public void prepareSuccessView(MonitoringOutputData value) { monitoring = value; successes++; }
    @Override public void prepareFailView(ErrorOutputData value) { onFailure.run(); error = value; }
    @Override public void prepareStorageFailure(StorageFailureOutputData value) { onFailure.run(); storage = value; }
}
