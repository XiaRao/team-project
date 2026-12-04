package use_case.create_task;
import use_case.common.FailureOutputBoundary;
public interface CreateTaskOutputBoundary extends FailureOutputBoundary {
    void prepareSuccessView(CreateTaskOutputData output);
}
