package use_case.edit_task;
import entity.StudentTask;
import use_case.persistence.UserLoader;
public interface EditTaskUserDataAccessInterface extends UserLoader { void updateTask(StudentTask candidate); }
