package use_case.login;
import use_case.common.FailureOutputBoundary;
public interface LoginOutputBoundary extends FailureOutputBoundary {
    void prepareSuccessView(LoginOutputData output);
}
