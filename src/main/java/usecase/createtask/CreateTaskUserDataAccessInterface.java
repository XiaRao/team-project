package usecase.createtask;

import entity.StudentTask;
import usecase.persistence.UserLoader;

/** Provides persistence operations required while creating a task. */
public interface CreateTaskUserDataAccessInterface extends UserLoader {
  /** Persists a newly created task and its next identifier. */
  void saveTask(StudentTask candidate, int proposedNextTaskId);
}
