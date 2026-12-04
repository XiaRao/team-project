package use_case.delete_task;
import use_case.common.FailureOutputBoundary;
public interface DeleteTaskOutputBoundary extends FailureOutputBoundary {
    void prepareSuccessView(DeleteTaskOutputData output);
}
