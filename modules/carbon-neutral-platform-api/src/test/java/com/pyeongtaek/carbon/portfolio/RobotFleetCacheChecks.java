package com.pyeongtaek.carbon.portfolio;

import java.time.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static com.pyeongtaek.carbon.portfolio.RobotFleetCache.*;

public final class RobotFleetCacheChecks {
    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2020-01-01T00:00:00Z");
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        public Instant instant() { return now; }
        void advance(long seconds) { now = now.plusSeconds(seconds); }
    }
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        TestClock clock = new TestClock();
        var cache = new RobotFleetCache(clock, Duration.ofSeconds(20), Duration.ofSeconds(180));
        var calls = new AtomicInteger();
        var a = new Observation("DEMO-A", Motion.MOVING, new Point(20, 40));
        var b = new Observation("DEMO-B", Motion.CHARGING, new Point(60, 30));
        var initial = cache.read(() -> { calls.incrementAndGet(); return List.of(a, b); });
        check(initial.devices().size() == 2 && initial.latestAttemptSucceeded(), "initial");
        cache.read(() -> { calls.incrementAndGet(); return List.of(); });
        check(calls.get() == 1, "cache throttles duplicate reads");
        clock.advance(20);
        var failure = cache.read(() -> { throw new IllegalStateException(); });
        check(!failure.latestAttemptSucceeded() && failure.successfulAt().equals(initial.successfulAt()), "last success survives");
        check(failure.devices().get(0).reception() == Reception.CURRENT, "one failure is not stale");
        check(!failure.devices().get(0).pointIsCurrent(), "do not present cached position as fresh");
        clock.advance(160);
        var stale = cache.read(() -> { throw new IllegalStateException(); });
        check(stale.devices().stream().allMatch(d -> d.reception() == Reception.STALE), "boundary expires");
        clock.advance(20);
        var recovered = cache.read(() -> List.of(new Observation(a.id(), Motion.IDLE, null)));
        check(recovered.devices().get(0).reception() == Reception.CURRENT && recovered.latestAttemptSucceeded(), "recovery");
        check(recovered.devices().get(0).lastPoint().equals(a.point()) && !recovered.devices().get(0).pointIsCurrent(), "missing coordinates cached");
        check(recovered.devices().get(1).reception() == Reception.STALE, "omitted robot remains stale");
        clock.advance(20);
        var invalid = cache.read(() -> List.of(a,a));
        check(!invalid.latestAttemptSucceeded() && invalid.devices().get(0).motion() == Motion.IDLE, "invalid duplicate payload rejected atomically");
        System.out.println("RobotFleetCache: 10 checks passed");
    }
}
