package com.pyeongtaek.carbon.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

@Service
public class CitizenParticipationService {
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    @Autowired
    public CitizenParticipationService(NamedParameterJdbcTemplate jdbc) {
        this(jdbc, Clock.system(ZoneId.of("Asia/Seoul")));
    }

    CitizenParticipationService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock.withZone(ZoneId.of("Asia/Seoul"));
    }

    // g5_yn is committed with the successful CityCube response (200 or 226).
    // Aggregate activities, not attempt logs: retries must never multiply rewards.
    // TESTG5001/01 is the confirmed "G5 전송 검증" fixture, not citizen activity.
    // Match its full unique key rather than guessing from citizens' IDs or activity names.
    static final String SUMMARY_SQL = """
            SELECT COUNT(DISTINCT NULLIF(BTRIM(did_id), '')) AS citizen_count,
                   COALESCE(SUM(amt) FILTER (WHERE g5_yn = 'Y'), 0) AS total_rewards
            FROM reward.reward_activity
            WHERE NOT (rew_id = 'TESTG5001' AND act_id = '01')
              AND reg_dt >= :start AND reg_dt <= :now
            """;

    @Transactional(readOnly = true)
    public Summary getStats() { return getStats(null); }

    @Transactional(readOnly = true)
    public Summary getStats(Integer requestedYear) {
        LocalDateTime now = LocalDateTime.now(clock);
        int year = HomeYear.resolve(requestedYear, now.toLocalDate());
        LocalDateTime start = java.time.LocalDate.of(year, 1, 1).atStartOfDay();
        if (year < now.getYear()) now = start.plusYears(1).minusNanos(1000);
        Map<String, Object> row = jdbc.queryForMap(SUMMARY_SQL, Map.of("start", start, "now", now));
        return new Summary(year, ((Number) row.get("citizen_count")).longValue(),
                new BigDecimal(row.get("total_rewards").toString()));
    }

    public record Summary(int year, long citizenCount, BigDecimal totalRewards) {}
}
