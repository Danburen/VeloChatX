package cn.nitrowater.velochatx.testsupport;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A manually advanced clock for deterministic expiry tests. */
public final class MutableClock extends Clock {

    private Instant instant;
    private final ZoneId zone;

    public MutableClock(long epochMillis) {
        this(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC);
    }

    /**
     * Create a clock at the given instant.
     */
    public MutableClock(Instant instant, ZoneId zone) {
        this.instant = instant;
        this.zone = zone;
    }

    public void set(long epochMillis) {
        this.instant = Instant.ofEpochMilli(epochMillis);
    }

    public void advance(Duration duration) {
        this.instant = instant.plus(duration);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableClock(instant, zone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
