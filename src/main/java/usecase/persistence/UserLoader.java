package usecase.persistence;

import entity.StudentTaskUser;

/** Loads a task-owning user by identifier. */
public interface UserLoader {
  /** Returns the task-owning user with the supplied identifier. */
  StudentTaskUser loadUser(int userId);
}
