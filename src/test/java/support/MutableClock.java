package support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/** Allows integration tests to cross midnight without waiting for wall-clock time. */
public final class MutableClock extends Clock {
    private final AtomicReference<Instant> current;
    private final ZoneId zone;

    public MutableClock(Clock initial) {
        this(new AtomicReference<>(initial.instant()), initial.getZone());
    }

    private MutableClock(AtomicReference<Instant> current, ZoneId zone) {
        this.current = current;
        this.zone = zone;
    }

    public void setInstant(Instant instant) { current.set(instant); }

    @Override public ZoneId getZone() { return zone; }

    @Override public Clock withZone(ZoneId newZone) { return new MutableClock(current, newZone); }

    @Override public Instant instant() { return current.get(); }
}
