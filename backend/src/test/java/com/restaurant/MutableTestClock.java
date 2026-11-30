package com.restaurant;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Deterministic mutable {@link Clock} for integration tests (e.g., RN04 delayed delivery in E2E-04 / TC-CAN-03)
 * without requiring domain setters or JDK-agent Mockito mocking of {@link Clock}.
 */
public class MutableTestClock extends Clock {

    private final ZoneId zone;
    private final AtomicReference<Duration> offset = new AtomicReference<>(Duration.ZERO);

    public MutableTestClock(ZoneId zone) {
        this(zone, Duration.ZERO);
    }

    private MutableTestClock(ZoneId zone, Duration initialOffset) {
        this.zone = zone;
        this.offset.set(initialOffset);
    }

    public void advance(Duration duration) {
        offset.updateAndGet(current -> current.plus(duration));
    }

    public void reset() {
        offset.set(Duration.ZERO);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId targetZone) {
        return new MutableTestClock(targetZone, offset.get());
    }

    @Override
    public Instant instant() {
        return Instant.now().plus(offset.get());
    }
}
