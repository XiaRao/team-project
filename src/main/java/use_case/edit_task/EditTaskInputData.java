package use_case.edit_task;
import use_case.common.TaskFields;
public final class EditTaskInputData {
    public enum Intent { LOAD, SAVE }
    public final Intent intent;
    public final int taskId;
    public final TaskFields fields;
    public EditTaskInputData(Intent intent, int taskId, TaskFields fields) {
        this.intent = intent; this.taskId = taskId; this.fields = fields;
    }
}
