package use_case.monitoring;
import use_case.common.FailureOutputBoundary;
public interface MonitoringOutputBoundary extends FailureOutputBoundary {
    void prepareSuccessView(MonitoringOutputData output);
}
