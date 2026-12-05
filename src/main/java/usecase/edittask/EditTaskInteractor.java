package usecase.edittask;

import entity.StudentTask;
import entity.StudentTaskUser;
import java.util.stream.Collectors;
import usecase.common.ErrorOutputData;
import usecase.common.StorageFailure;
import usecase.common.StorageFailureOutputData;
import usecase.common.TaskData;
import usecase.common.TaskInputParser;
import usecase.session.NotAuthenticated;
import usecase.session.SessionManagerBoundary;

/** Loads editable tasks or persists validated updates for the authenticated user. */
public final class EditTaskInteractor implements EditTaskInputBoundary {
  private final EditTaskUserDataAccessInterface users;
  private final SessionManagerBoundary session;
  private final EditTaskOutputBoundary output;

  /** Creates the task-editing use case with its required dependencies. */
  public EditTaskInteractor(EditTaskUserDataAccessInterface users,
                            SessionManagerBoundary session, EditTaskOutputBoundary output) {
    this.users = users;
    this.session = session;
    this.output = output;
  }

  @Override
  public void execute(EditTaskInputData input) {
    EditTaskOutputData result;
    try {
      TaskInputParser.Parsed fields = input.intent == EditTaskInputData.Intent.SAVE
          ? TaskInputParser.parse(input.fields, false) : null;
      StudentTaskUser owner = users.loadUser(session.getCurrentUserUniqueId());
      if (input.intent == EditTaskInputData.Intent.LOAD) {
        output.prepareTaskList(new EditTaskListOutputData(owner.getTasks().stream()
            .map(TaskData::from).collect(Collectors.toList())));
        return;
      }
      StudentTask original = owner.getTask(input.taskId);
      if (original == null) {
        output.prepareFailView(new ErrorOutputData("Task not found."));
        return;
      }
      StudentTask candidate = original.withUpdatedFields(
          fields.title, fields.description, fields.deadline,
          fields.hours, fields.progress, fields.difficulty);
      users.updateTask(candidate);
      // No callbacks or fallible storage reads between commit and publication.
      owner.removeTask(original);
      owner.addTask(candidate);
      result = new EditTaskOutputData(TaskData.from(candidate), "Task saved successfully.");
    } catch (TaskInputParser.InvalidInput failure) {
      output.prepareFailView(failure.error);
      return;
    } catch (StorageFailure failure) {
      output.prepareStorageFailure(new StorageFailureOutputData(failure.operation));
      return;
    } catch (NotAuthenticated | IllegalArgumentException | IllegalStateException failure) {
      output.prepareFailView(new ErrorOutputData(failure.getMessage()));
      return;
    }
    output.prepareSuccessView(result);
  }
}
