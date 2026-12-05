package usecase.signup;

import entity.StudentTaskUser;

/** Provides persistence operations required while registering an account. */
public interface SignUpUserDataAccessInterface {
  /** Tests whether a username already exists. */
  boolean existsByUsername(String username);

  /** Persists a new account and proposed next global identifier. */
  void saveUser(StudentTaskUser candidate, int proposedNextUserId);
}
