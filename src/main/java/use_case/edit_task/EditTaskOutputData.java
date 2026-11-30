package use_case.edit_task;

import entity.DifficultyLevel;
import java.time.LocalDate;

public class EditTaskOutputData {
    private final int uniqueTaskId;
    private final int uniqueUserId;
    private final String title;
    private final String description;
    private final LocalDate deadline;
    private final double estimatedHoursToCompleteTask;
    private final int completionProgress;
    private final DifficultyLevel difficultyLevel;

    public EditTaskOutputData (int uniqueTaskId, int uniqueUserId, String title, String description, LocalDate deadline, double estimatedHoursToCompleteTask, int completionProgress, DifficultyLevel difficultyLevel){
        this.uniqueTaskId = uniqueTaskId;
        this.uniqueUserId = uniqueUserId;
        this.title = title;
        this.description = description;
        this.deadline = deadline;
        this.estimatedHoursToCompleteTask = estimatedHoursToCompleteTask;
        this.completionProgress = completionProgress;
        this.difficultyLevel = difficultyLevel;
    }

    /*
     * Getters for EditTaskOutputData.
     */
    public int getUniqueTaskId(){return this.uniqueTaskId;}
    public int getUniqueUserId(){
        return this.uniqueUserId;
    }
    public String getTitle(){
        return this.title;
    }
    public String getDescription(){
        return this.description;
    }
    public LocalDate getDeadline(){
        return this.deadline;
    }
    public double getEstimatedHoursToCompleteTask(){
        return this.estimatedHoursToCompleteTask;
    }
    public int getCompletionProgress(){
        return this.completionProgress;
    }
    public DifficultyLevel getDifficultyLevel(){
        return this.difficultyLevel;
    }
}
