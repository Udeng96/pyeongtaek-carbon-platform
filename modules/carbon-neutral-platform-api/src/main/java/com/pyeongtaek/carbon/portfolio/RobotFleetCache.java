package com.pyeongtaek.carbon.portfolio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

/** Independent, network-free portfolio example. Coordinates are a synthetic 0..100 display plane. */
public final class RobotFleetCache {
    public enum Reception { CURRENT, STALE }
    public enum Motion { MOVING, IDLE, CHARGING, UNKNOWN }
    public record Point(double x, double y) {
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y) || x < 0 || x > 100 || y < 0 || y > 100)
                throw new IllegalArgumentException("Invalid demo coordinates");
        }
    }
    public record Observation(String id, Motion motion, Point point) {
        public Observation {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("id");
            Objects.requireNonNull(motion);
        }
    }
    public record Device(String id, Motion motion, Point lastPoint, boolean pointIsCurrent,
                         Instant lastObservedAt, Reception reception) {}
    public record Snapshot(Instant attemptedAt, Instant successfulAt, boolean latestAttemptSucceeded,
                           List<Device> devices) {}
    private record Entry(Observation observation, Point point, boolean pointReported, Instant received) {}

    private final Clock clock;
    private final Duration minimumInterval;
    private final Duration staleAfter;
    private final Map<String, Entry> roster = new LinkedHashMap<>();
    private Instant attemptedAt;
    private Instant successfulAt;
    private boolean latestAttemptSucceeded;

    public RobotFleetCache(Clock clock, Duration minimumInterval, Duration staleAfter) {
        this.clock = Objects.requireNonNull(clock);
        this.minimumInterval = Objects.requireNonNull(minimumInterval);
        this.staleAfter = Objects.requireNonNull(staleAfter);
        if (minimumInterval.isNegative() || minimumInterval.isZero()
                || staleAfter.compareTo(minimumInterval) <= 0)
            throw new IllegalArgumentException("Require 0 < interval < stale threshold");
    }

    /** Coalesce concurrent readers; a failed refresh also consumes its refresh interval. */
    public synchronized Snapshot read(Supplier<List<Observation>> source) {
        Instant now = clock.instant();
        if (attemptedAt == null || !now.isBefore(attemptedAt.plus(minimumInterval))) {
            try {
                List<Observation> observations = List.copyOf(source.get());
                Map<String, Observation> unique = new LinkedHashMap<>();
                for (Observation item : observations)
                    if (unique.putIfAbsent(item.id(), item) != null)
                        throw new IllegalArgumentException("Duplicate device");
                Instant received = clock.instant();
                unique.forEach((id, item) -> {
                    Entry previous = roster.get(id);
                    Point point = item.point() != null ? item.point() : previous == null ? null : previous.point();
                    roster.put(id, new Entry(item, point, item.point() != null, received));
                });
                successfulAt = received;
                latestAttemptSucceeded = true;
            } catch (RuntimeException ex) {
                // Preserve observations and coordinates. No credentials or upstream error text in response.
                latestAttemptSucceeded = false;
            } finally {
                attemptedAt = clock.instant();
            }
        }
        return snapshot(clock.instant());
    }

    private Snapshot snapshot(Instant now) {
        List<Device> devices = roster.entrySet().stream().map(row -> {
            Entry e = row.getValue();
            boolean current = now.isBefore(e.received().plus(staleAfter));
            // Retained coordinates are not a new position when a device was omitted, returned no point,
            // or the latest query failed. Distinguish position provenance from reception status.
            return new Device(row.getKey(), e.observation().motion(), e.point(),
                    current && e.pointReported() && latestAttemptSucceeded && e.received().equals(successfulAt),
                    e.received(), current ? Reception.CURRENT : Reception.STALE);
        }).sorted(Comparator.comparing(Device::id)).toList();
        return new Snapshot(attemptedAt, successfulAt, latestAttemptSucceeded, devices);
    }
}
