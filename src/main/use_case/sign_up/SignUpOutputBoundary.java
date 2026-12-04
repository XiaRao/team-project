package use_case.sign_up;
import use_case.common.FailureOutputBoundary;
public interface SignUpOutputBoundary extends FailureOutputBoundary {
    void prepareSuccessView(SignUpOutputData output);
}
