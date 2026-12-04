package interface_adapter.create_task;
import use_case.common.*;
public final class CreateTaskState {
    public final TaskFields draft;
    public final String message;
    public final ErrorOutputData error;
    public CreateTaskState() { this(TaskFields.empty(), "", null); }
    public CreateTaskState(TaskFields draft, String message, ErrorOutputData error) { this.draft = draft; this.message = message; this.error = error; }
    public CreateTaskState withDraft(TaskFields draft) { return new CreateTaskState(draft, message, error); }
    public CreateTaskState withError(ErrorOutputData error) { return new CreateTaskState(draft, "", error); }
}
