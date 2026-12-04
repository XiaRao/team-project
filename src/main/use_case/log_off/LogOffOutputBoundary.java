package use_case.log_off;
import use_case.common.FailureOutputBoundary;
public interface LogOffOutputBoundary extends FailureOutputBoundary {
    void prepareSuccessView(LogOffOutputData output);
}
