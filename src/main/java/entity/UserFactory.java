package entity;

/**
 * Generates sequential user IDs for concrete user factories.
 *
 * <p>Use a counter memento for persisted changes. Save its proposed counter,
 * commit it after the SQL commit, then publish the candidate user.
 * Serialize operations on this factory; the memento covers only its counter.
 */
public abstract class UserFactory {
  private int nextUniqueId;
  private CounterMemento activeMemento;

  /** Creates a factory whose next generated user identifier starts at one. */
  protected UserFactory() {
    this(1);
  }

  /**
   * Accepts the next available ID, including a value restored from storage.
   */
  protected UserFactory(int nextUniqueId) {
    if (nextUniqueId <= 0) {
      throw new IllegalArgumentException("The next user unique ID must be positive.");
    }

    this.nextUniqueId = nextUniqueId;
  }

  /** Reserves and returns the next available user identifier. */
  protected int generateNextUniqueId() {
    if (nextUniqueId == Integer.MAX_VALUE) {
      throw new IllegalStateException("No more user IDs can be generated.");
    }

    return nextUniqueId++;
  }

  /**
   * Returns the committed counter without consuming an ID.
   */
  public int getNextUniqueId() {
    return activeMemento == null ? nextUniqueId : activeMemento.savedNextUniqueId;
  }

  /**
   * Opens a counter change that rolls back on close unless committed.
   */
  public CounterMemento beginCounterChange() {
    if (activeMemento != null) {
      throw new IllegalStateException("A counter change is already active.");
    }
    activeMemento = new CounterMemento();
    return activeMemento;
  }

  /**
   * An opaque counter snapshot bound to this factory and one change scope.
   */
  public final class CounterMemento implements AutoCloseable {
    private final int savedNextUniqueId = nextUniqueId;
    private boolean closed;

    private CounterMemento() {
    }

    /**
     * Returns the proposed counter to save with the candidate user.
     */
    public int getProposedNextUniqueId() {
      ensureOpen();
      return nextUniqueId;
    }

    /**
     * Publishes the proposed counter; call only after a successful SQL commit.
     */
    public void commit() {
      ensureOpen();
      activeMemento = null;
      closed = true;
    }

    /**
     * Restores an uncommitted counter; repeated calls have no effect.
     */
    @Override
    public void close() {
      if (!closed) {
        nextUniqueId = savedNextUniqueId;
        activeMemento = null;
        closed = true;
      }
    }

    private void ensureOpen() {
      if (closed) {
        throw new IllegalStateException("The counter memento is closed.");
      }
    }
  }
}
