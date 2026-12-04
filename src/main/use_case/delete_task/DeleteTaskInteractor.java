package use_case.delete_task;
import entity.StudentTask;
import entity.StudentTaskUser;
import use_case.common.*;
import use_case.session.*;
/** Confirmation belongs to the View; execute is called only after confirmation. */
public final class DeleteTaskInteractor implements DeleteTaskInputBoundary {
    private final DeleteTaskUserDataAccessInterface users;
    private final SessionManagerBoundary session;
    private final DeleteTaskOutputBoundary output;
    public DeleteTaskInteractor(DeleteTaskUserDataAccessInterface users, SessionManagerBoundary session, DeleteTaskOutputBoundary output) {
        this.users = users; this.session = session; this.output = output;
    }
    @Override public void execute(DeleteTaskInputData input) {
        DeleteTaskOutputData result;
        try {
            int userId = session.getCurrentUserUniqueId();
            StudentTaskUser owner = users.loadUser(userId);
            StudentTask original = owner.getTask(input.taskId);
            if (original == null) { output.prepareFailView(new ErrorOutputData("Task not found.")); return; }
            users.deleteTask(userId, input.taskId);
            owner.removeTask(original);
            result = new DeleteTaskOutputData(userId, input.taskId, "Task deleted successfully.");
        } catch (StorageFailure failure) {
            output.prepareStorageFailure(new StorageFailureOutputData(failure.operation)); return;
        } catch (NotAuthenticated failure) {
            output.prepareFailView(new ErrorOutputData(failure.getMessage())); return;
        }
        output.prepareSuccessView(result);
    }
}
