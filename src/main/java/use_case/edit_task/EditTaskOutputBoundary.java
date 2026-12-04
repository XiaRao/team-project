package use_case.edit_task;
import use_case.common.FailureOutputBoundary;
public interface EditTaskOutputBoundary extends FailureOutputBoundary {
    void prepareSuccessView(EditTaskOutputData output);
    void prepareTaskList(EditTaskListOutputData output);
}
