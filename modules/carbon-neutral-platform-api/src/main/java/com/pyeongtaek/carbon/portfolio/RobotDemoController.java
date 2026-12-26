package com.pyeongtaek.carbon.portfolio;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import java.time.*;
import java.util.List;
import static com.pyeongtaek.carbon.portfolio.RobotFleetCache.*;

/** Opt-in, isolated demo. Each request runs a deterministic synthetic scenario, never an external API. */
@RestController
@ConditionalOnProperty(name = "portfolio.robot-demo.enabled", havingValue = "true")
@RequestMapping("/api/stats/portfolio")
public class RobotDemoController {
    @GetMapping(value = "/map", produces = "text/html;charset=UTF-8")
    public Resource map() { return new ClassPathResource("portfolio/robot-map.html"); }

    @GetMapping("/robots")
    public Snapshot robots(@RequestParam(name = "scenario", defaultValue = "healthy") String scenario) {
        if (!List.of("healthy", "transient", "stale").contains(scenario))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid scenario");
        var clock = new DemoClock();
        // Example-only timings, independent of production configuration.
        var cache = new RobotFleetCache(clock, Duration.ofSeconds(20), Duration.ofMinutes(3));
        var initial = cache.read(() -> List.of(
                new Observation("DEMO-A", Motion.MOVING, new Point(30, 60)),
                new Observation("DEMO-B", Motion.CHARGING, new Point(76, 35))));
        if (scenario.equals("healthy")) return initial;
        clock.now = clock.now.plusSeconds(scenario.equals("stale") ? 180 : 20);
        return cache.read(() -> { throw new IllegalStateException("simulated upstream failure"); });
    }

    private static final class DemoClock extends Clock {
        Instant now = Instant.parse("2020-01-01T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }
}
