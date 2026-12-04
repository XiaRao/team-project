package use_case.create_task;
public final class CreateTaskOutputData {
    public final use_case.common.TaskData task;
    public final String confirmation;
    public CreateTaskOutputData(use_case.common.TaskData task, String confirmation) {
        this.task = task;
        this.confirmation = confirmation;
    }
}
