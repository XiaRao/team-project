package use_case.create_task;
import entity.StudentTask;
import use_case.persistence.UserLoader;
public interface CreateTaskUserDataAccessInterface extends UserLoader {
    void saveTask(StudentTask candidate, int proposedNextTaskId);
}
