package usecase.login;

import entity.StudentTaskUser;
import java.util.Objects;
import usecase.common.ErrorOutputData;
import usecase.common.StorageFailure;
import usecase.common.StorageFailureOutputData;
import usecase.session.SessionManagerBoundary;

/** Authenticates a user and establishes the authenticated session. */
public final class LoginInteractor implements LoginInputBoundary {
  private final LoginDataAccessInterface users;
  private final SessionManagerBoundary session;
  private final LoginOutputBoundary output;

  /** Creates the authentication use case with its required dependencies. */
  public LoginInteractor(LoginDataAccessInterface users, SessionManagerBoundary session,
                         LoginOutputBoundary output) {
    this.users = users;
    this.session = session;
    this.output = output;
  }

  @Override
  public void execute(LoginInputData input) {
    LoginOutputData result;
    try {
      AccountCredentials credentials = users.findByUsername(input.username);
      if (credentials == null || !Objects.equals(credentials.password, input.password)) {
        output.prepareFailView(new ErrorOutputData("Invalid username or password."));
        return;
      }
      StudentTaskUser user = users.loadUser(credentials.userId);
      session.setCurrentUserUniqueId(user.getUniqueUserId());
      result = new LoginOutputData(
          user.getUniqueUserId(), user.getUsername(), "You are now logged in.");
    } catch (StorageFailure failure) {
      output.prepareStorageFailure(new StorageFailureOutputData(failure.operation));
      return;
    }
    output.prepareSuccessView(result);
  }
}
