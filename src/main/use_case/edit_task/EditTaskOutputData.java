package use_case.edit_task;
public final class EditTaskOutputData {
    public final use_case.common.TaskData task;
    public final String confirmation;
    public EditTaskOutputData(use_case.common.TaskData task, String confirmation) {
        this.task = task;
        this.confirmation = confirmation;
    }
}
