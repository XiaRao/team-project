package use_case.login;
import entity.StudentTaskUser;
import use_case.common.*;
import use_case.session.SessionManagerBoundary;
import java.util.Objects;
public final class LoginInteractor implements LoginInputBoundary {
    private final LoginDataAccessInterface users;
    private final SessionManagerBoundary session;
    private final LoginOutputBoundary output;
    public LoginInteractor(LoginDataAccessInterface users, SessionManagerBoundary session, LoginOutputBoundary output) {
        this.users = users; this.session = session; this.output = output;
    }
    @Override public void execute(LoginInputData input) {
        LoginOutputData result;
        try {
            AccountCredentials credentials = users.findByUsername(input.username);
            if (credentials == null || !Objects.equals(credentials.password, input.password)) {
                output.prepareFailView(new ErrorOutputData("Invalid username or password.")); return;
            }
            StudentTaskUser user = users.loadUser(credentials.userId);
            session.setCurrentUserUniqueId(user.getUniqueUserId());
            result = new LoginOutputData(user.getUniqueUserId(), user.getUsername(), "You are now logged in.");
        } catch (StorageFailure failure) {
            output.prepareStorageFailure(new StorageFailureOutputData(failure.operation)); return;
        }
        output.prepareSuccessView(result);
    }
}
