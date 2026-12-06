package entity;

/** Represents the three supported task difficulty levels. */
public enum DifficultyLevel {

  DIFFICULT("Difficult"),
  AVERAGE("Average"),
  EASY("Easy");

  private final String displayName;

  DifficultyLevel(String displayName) {
    this.displayName = displayName;
  }

  public String getDisplayName() {
    return displayName;
  }

  @Override
  public String toString() {
    return displayName;
  }
}
