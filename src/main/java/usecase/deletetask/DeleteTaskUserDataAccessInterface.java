package usecase.deletetask;

import usecase.persistence.UserLoader;

/** Provides persistence operations required while deleting a task. */
public interface DeleteTaskUserDataAccessInterface extends UserLoader {
  /** Deletes the task owned by a user. */
  void deleteTask(int userId, int taskId);
}
