package use_case.edit_task;
import use_case.common.TaskData;
import java.util.List;
public final class EditTaskListOutputData {
    public final List<TaskData> tasks;
    public EditTaskListOutputData(List<TaskData> tasks) { this.tasks = List.copyOf(tasks); }
}
