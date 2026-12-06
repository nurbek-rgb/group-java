package kz.taxi.simulation;

import java.time.*;
import java.util.concurrent.atomic.AtomicReference;

/** Shared virtual UTC time; advancing never blocks the caller. */
public final class SimulationClock extends Clock {
    private final AtomicReference<Instant> time;
    private final ZoneId zone;
    public SimulationClock(Instant start) { this(new AtomicReference<>(start), ZoneOffset.UTC); }
    private SimulationClock(AtomicReference<Instant> time, ZoneId zone) { this.time = time; this.zone = zone; }
    public void advance(Duration duration) {
        if (duration.isNegative()) throw new IllegalArgumentException("Time cannot move backwards");
        time.updateAndGet(value -> value.plus(duration));
    }
    @Override public ZoneId getZone() { return zone; }
    @Override public Clock withZone(ZoneId zone) { return new SimulationClock(time, zone); }
    @Override public Instant instant() { return time.get(); }
}
