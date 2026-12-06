package usecase.login;

import usecase.persistence.UserLoader;

/** Provides account lookup and user loading for authentication. */
public interface LoginDataAccessInterface extends UserLoader {
  /** Finds persisted credentials by username. */
  AccountCredentials findByUsername(String username);
}
