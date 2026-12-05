package usecase.deletetask;

import entity.StudentTask;
import entity.StudentTaskUser;
import usecase.common.ErrorOutputData;
import usecase.common.StorageFailure;
import usecase.common.StorageFailureOutputData;
import usecase.session.NotAuthenticated;
import usecase.session.SessionManagerBoundary;

/**
 * Confirmation belongs to the View; execute is called only after confirmation.
 */
public final class DeleteTaskInteractor implements DeleteTaskInputBoundary {
  private final DeleteTaskUserDataAccessInterface users;
  private final SessionManagerBoundary session;
  private final DeleteTaskOutputBoundary output;

  /** Creates the task-deletion use case with its required dependencies. */
  public DeleteTaskInteractor(DeleteTaskUserDataAccessInterface users,
                              SessionManagerBoundary session, DeleteTaskOutputBoundary output) {
    this.users = users;
    this.session = session;
    this.output = output;
  }

  @Override
  public void execute(DeleteTaskInputData input) {
    DeleteTaskOutputData result;
    try {
      int userId = session.getCurrentUserUniqueId();
      StudentTaskUser owner = users.loadUser(userId);
      StudentTask original = owner.getTask(input.taskId);
      if (original == null) {
        output.prepareFailView(new ErrorOutputData("Task not found."));
        return;
      }
      users.deleteTask(userId, input.taskId);
      owner.removeTask(original);
      result = new DeleteTaskOutputData(userId, input.taskId, "Task deleted successfully.");
    } catch (StorageFailure failure) {
      output.prepareStorageFailure(new StorageFailureOutputData(failure.operation));
      return;
    } catch (NotAuthenticated failure) {
      output.prepareFailView(new ErrorOutputData(failure.getMessage()));
      return;
    }
    output.prepareSuccessView(result);
  }
}
