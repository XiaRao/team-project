package entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stores tasks in groups identified by enum constants.
 *
 * <p>Subclasses define the grouping rules and populate the corresponding lists.
 * They are also responsible for updating group membership when task fields change.
 *
 * @param <T> the type of task stored in each group
 * @param <S> the enum whose constants identify the groups
 */
public abstract class Classification<T extends Task, S extends Enum<S>> {
  /**
   * Maps each group to its stored, mutable task list.
   */
  private Map<S, List<T>> groupedTasks;

  /**
   * Initializes an empty task list for every constant in the supplied enum.
   *
   * @param status the nonnull enum class defining the available groups
   * @throws NullPointerException if status is null
   */
  public Classification(Class<S> status) {
    this.groupedTasks = new HashMap<>();
    for (S group : status.getEnumConstants()) {
      groupedTasks.put(group, new ArrayList<>());
    }
  }

  /**
   * Replaces a group's task list with a shallow copy of the supplied list.
   *
   * <p>Later additions or removals in the supplied list do not affect the stored
   * list. The task objects themselves remain shared, so changes to their fields
   * are visible through either list.
   *
   * <p>Supplying an empty list clears the group. Subclasses are responsible for
   * ensuring that the supplied tasks satisfy the group's classification rules.
   *
   * @param group the group whose task list is replaced
   * @param tasks the nonnull list of task references to copy, in iteration order
   * @throws NullPointerException if tasks is null
   */
  public void setTasks(S group, List<T> tasks) {
    List<T> newTasks = new ArrayList<>();
    for (T task : tasks) {
      newTasks.add(task);
    }
    this.groupedTasks.put(group, newTasks);
  }

  /**
   * Returns the stored task list for a group.
   *
   * <p>The returned list is mutable. Adding or removing tasks through it directly
   * changes the group's contents in this classification.
   *
   * @param group the group to retrieve
   * @return the stored mutable list, or null if the group has no mapping
   */
  public List<T> getTasks(S group) {
    return groupedTasks.get(group);
  }
}