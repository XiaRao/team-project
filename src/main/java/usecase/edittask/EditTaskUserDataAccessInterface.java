package usecase.edittask;

import entity.StudentTask;
import usecase.persistence.UserLoader;

/** Provides persistence operations required while editing a task. */
public interface EditTaskUserDataAccessInterface extends UserLoader {
  /** Persists the candidate task that replaces its previous saved version. */
  void updateTask(StudentTask candidate);
}
