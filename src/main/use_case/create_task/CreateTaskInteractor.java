package use_case.create_task;
import entity.StudentTask;
import entity.StudentTaskUser;
import entity.TaskFactory;
import use_case.common.*;
import use_case.session.*;
public final class CreateTaskInteractor implements CreateTaskInputBoundary {
    private final CreateTaskUserDataAccessInterface users;
    private final SessionManagerBoundary session;
    private final CreateTaskOutputBoundary output;
    public CreateTaskInteractor(CreateTaskUserDataAccessInterface users, SessionManagerBoundary session, CreateTaskOutputBoundary output) {
        this.users = users; this.session = session; this.output = output;
    }
    @Override public void execute(CreateTaskInputData input) {
        CreateTaskOutputData result;
        try {
            TaskInputParser.Parsed fields = TaskInputParser.parse(input.fields, true);
            StudentTaskUser owner = users.loadUser(session.getCurrentUserUniqueId());
            try (TaskFactory.CounterMemento counter = owner.studentTaskFactory.beginCounterChange()) {
                StudentTask candidate = owner.studentTaskFactory.createStudentTask(fields.title, fields.description,
                        fields.deadline, fields.hours, fields.progress, fields.difficulty);
                users.saveTask(candidate, counter.getProposedNextTaskUniqueId());
                counter.commit();
                owner.addTask(candidate);
                result = new CreateTaskOutputData(TaskData.from(candidate), "Task created successfully.");
            }
        } catch (TaskInputParser.InvalidInput failure) {
            output.prepareFailView(failure.error); return;
        } catch (StorageFailure failure) {
            output.prepareStorageFailure(new StorageFailureOutputData(failure.operation)); return;
        } catch (NotAuthenticated | IllegalArgumentException | IllegalStateException failure) {
            output.prepareFailView(new ErrorOutputData(failure.getMessage())); return;
        }
        output.prepareSuccessView(result);
    }
}
