package use_case.delete_task;
import use_case.persistence.UserLoader;
public interface DeleteTaskUserDataAccessInterface extends UserLoader { void deleteTask(int userId, int taskId); }
