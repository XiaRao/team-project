package interface_adapter.edit_task;
import use_case.common.*;
import java.util.List;
public final class EditTaskState {
    public final List<TaskData> tasks;
    public final Integer selectedTaskId;
    public final TaskFields draft;
    public final String message;
    public final ErrorOutputData error;
    public EditTaskState() { this(List.of(), null, TaskFields.empty(), "", null); }
    public EditTaskState(List<TaskData> tasks, Integer selectedTaskId, TaskFields draft, String message, ErrorOutputData error) {
        this.tasks = List.copyOf(tasks); this.selectedTaskId = selectedTaskId; this.draft = draft; this.message = message; this.error = error;
    }
    public EditTaskState select(Integer taskId) {
        TaskData task = tasks.stream().filter(row -> taskId != null && row.taskId == taskId).findFirst().orElse(null);
        return new EditTaskState(tasks, task == null ? null : task.taskId, task == null ? TaskFields.empty() : task.fields(), "", null);
    }
    public EditTaskState withDraft(TaskFields draft) { return new EditTaskState(tasks, selectedTaskId, draft, message, error); }
    public EditTaskState withError(ErrorOutputData error) { return new EditTaskState(tasks, selectedTaskId, draft, "", error); }
}
