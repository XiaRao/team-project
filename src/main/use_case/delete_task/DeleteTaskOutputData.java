package use_case.delete_task;
public final class DeleteTaskOutputData {
    public final int userId;
    public final int taskId;
    public final String confirmation;
    public DeleteTaskOutputData(int userId, int taskId, String confirmation) {
        this.userId = userId;
        this.taskId = taskId;
        this.confirmation = confirmation;
    }
}
