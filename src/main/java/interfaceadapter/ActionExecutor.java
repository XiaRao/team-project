package interfaceadapter;

/** Executes work through the application's configured action executor. */
@FunctionalInterface
public interface ActionExecutor {
  /**
   * Executes the supplied unit of work.
   *
   * @param action work to execute
   */
  void execute(Runnable action);
}
