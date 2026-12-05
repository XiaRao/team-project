package entity;

/** Identifies supported task selection and ordering strategies for monitoring. */
public enum SortingStrategy {

  BY_DUE_DATE(
      "By Due Date",
      "Task with earliest deadline shown first"
  ),
  BY_SUGGESTED_HOURS_TO_WORK_PER_DAY(
      "By Suggested Hours To Work Per Day",
      "Task with most hours per day shown first"
  ),
  BY_DIFFICULTY_LEVEL(
      "By Difficulty Level",
      "Most difficult task shown first"
  );

  private final String displayName;
  private final String context;

  SortingStrategy(String displayName, String context) {
    this.displayName = displayName;
    this.context = context;
  }

  public String getDisplayName() {
    return this.displayName;
  }

  public String getContext() {
    return this.context;
  }

  @Override
  public String toString() {
    return this.displayName + " - " + this.context;
  }
}
