package use_case.log_off;
import use_case.session.SessionManagerBoundary;
public final class LogOffInteractor implements LogOffInputBoundary {
    private final SessionManagerBoundary session;
    private final LogOffOutputBoundary output;
    public LogOffInteractor(SessionManagerBoundary session, LogOffOutputBoundary output) {
        this.session = session; this.output = output;
    }
    @Override public void execute(LogOffInputData input) {
        session.clearUser();
        output.prepareSuccessView(new LogOffOutputData("You are now logged off."));
    }
}
