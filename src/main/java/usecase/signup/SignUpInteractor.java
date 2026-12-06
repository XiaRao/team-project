package usecase.signup;

import entity.StudentTaskUser;
import entity.StudentUserFactory;
import entity.UserFactory;
import usecase.common.ErrorOutputData;
import usecase.common.StorageFailure;
import usecase.common.StorageFailureOutputData;

/** Validates and persists a new account with its selected holiday country. */
public final class SignUpInteractor implements SignUpInputBoundary {
  private final SignUpUserDataAccessInterface users;
  private final StudentUserFactory factory;
  private final SignUpOutputBoundary output;

  /** Creates the account-registration use case with its required dependencies. */
  public SignUpInteractor(SignUpUserDataAccessInterface users, StudentUserFactory factory,
                          SignUpOutputBoundary output) {
    this.users = users;
    this.factory = factory;
    this.output = output;
  }

  @Override
  public void execute(SignUpInputData input) {
    if (input.country == null) {
      output.prepareFailView(new ErrorOutputData(
          java.util.Collections.singletonMap("country", "Select a country.")));
      return;
    }
    SignUpOutputData result;
    try {
      if (users.existsByUsername(input.username)) {
        output.prepareFailView(new ErrorOutputData("Username already exists."));
        return;
      }
      try (UserFactory.CounterMemento counter = factory.beginCounterChange()) {
        StudentTaskUser candidate = factory.createStudentUser(
            input.username, input.password, input.country);
        users.saveUser(candidate, counter.getProposedNextUniqueId());
        counter.commit();
        // The SQL repository has no account cache to publish. The factory is now committed.
        result = new SignUpOutputData(
            candidate.getUniqueUserId(), candidate.getUsername(), "Account created successfully.");
      }
    } catch (StorageFailure failure) {
      output.prepareStorageFailure(new StorageFailureOutputData(failure.operation));
      return;
    } catch (IllegalArgumentException | IllegalStateException failure) {
      output.prepareFailView(new ErrorOutputData(failure.getMessage()));
      return;
    }
    output.prepareSuccessView(result);
  }
}
