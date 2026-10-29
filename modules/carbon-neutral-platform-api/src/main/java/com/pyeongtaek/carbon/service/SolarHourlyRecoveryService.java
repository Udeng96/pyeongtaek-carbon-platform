package com.pyeongtaek.carbon.service;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Recover stored-history gaps without delaying application startup or the scheduler thread. */
@Slf4j
@Service
public class SolarHourlyRecoveryService {
    @org.springframework.beans.factory.annotation.Value("${app.preview.read-only:false}")
    private boolean readOnlyPreview;

    private final NamedParameterJdbcTemplate jdbc;
    private final G1BuildingSyncService sync;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        var thread = new Thread(task, "solar-hourly-recovery");
        thread.setDaemon(true);
        return thread;
    });

    @org.springframework.beans.factory.annotation.Autowired
    public SolarHourlyRecoveryService(NamedParameterJdbcTemplate jdbc, G1BuildingSyncService sync) {
        this(jdbc, sync, Clock.system(ZoneId.of("Asia/Seoul")));
    }
    SolarHourlyRecoveryService(NamedParameterJdbcTemplate jdbc, G1BuildingSyncService sync, Clock clock) {
        this.jdbc = jdbc; this.sync = sync; this.clock = clock;
    }

    static final String COVERAGE_SQL = """
        WITH days AS (
          SELECT generate_series(coalesce(least((SELECT min(active_from) FROM g1.krems_hourly_expected_plant),
            (SELECT min(sync_date) FROM g1.krems_hourly_sync_status)),
            DATE '2026-01-01'), CAST(:end AS timestamp)-interval '1 day',interval '1 day')::date AS day
        ), actual AS (
          SELECT sum_dt::date AS day,
            count(DISTINCT (h.plant_seq,date_trunc('hour',h.sum_dt))) FILTER (WHERE pow_gen IS NOT NULL) AS hours
          FROM g1.krems_stat_hourly h JOIN g1.krems_hourly_expected_plant p
            ON p.plant_seq=h.plant_seq AND p.active_from<=h.sum_dt::date GROUP BY sum_dt::date
        )
        SELECT d.day,count(p.plant_seq) AS plants,coalesce(a.hours,0) AS hours,
          coalesce(s.status,'UNVERIFIED') AS status
        FROM days d LEFT JOIN g1.krems_hourly_expected_plant p ON p.active_from<=d.day
        LEFT JOIN actual a ON a.day=d.day LEFT JOIN g1.krems_hourly_sync_status s ON s.sync_date=d.day
        GROUP BY d.day,a.hours,s.status ORDER BY d.day
        """;

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() { if (!readOnlyPreview) requestRecovery(); }

    /** Retry API failures and gaps even when the server stays running after recovery. */
    @Scheduled(cron = "0 10 * * * *", zone = "Asia/Seoul")
    public void retryMissingDays() { requestRecovery(); }

    void requestRecovery() {
        if (!running.compareAndSet(false, true)) return;
        try {
            worker.submit(() -> {
                try { recover(); }
                catch (Exception e) { log.error("[SolarRecovery] 복구 실패 — 다음 실행에서 재시도", e); }
                finally { running.set(false); }
            });
        } catch (RejectedExecutionException e) { running.set(false); }
    }

    void recover() {
        sync.refreshSolarExpectedPlants();
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Seoul")));
        var completeDays = new TreeMap<LocalDate,Boolean>();
        for (var row : jdbc.queryForList(COVERAGE_SQL, Map.of("end", today.plusDays(1).atStartOfDay()))) {
            var day = ((java.sql.Date)row.get("day")).toLocalDate();
            long plants = ((Number)row.get("plants")).longValue();
            long hours = ((Number)row.get("hours")).longValue();
            completeDays.put(day, plants > 0 && hours == plants * 24
                && "SUCCESS".equals(row.get("status")));
        }
        var dates = datesToRecover(today, completeDays);
        log.info("[SolarRecovery] 시간별 복구 시작: {}일 (오늘·어제 우선, 과거 누락/부분수신 포함)", dates.size());
        for (LocalDate date : dates) {
            if (Thread.currentThread().isInterrupted()) return;
            sync.syncKremsStatHourly(date.format(DateTimeFormatter.BASIC_ISO_DATE) + "00");
        }
        log.info("[SolarRecovery] {}일 조회 완료 — 원본 미제공/실패 날짜는 다음 실행에서 재조회", dates.size());
    }

    static List<LocalDate> datesToRecover(LocalDate today, SortedMap<LocalDate,Boolean> coverage) {
        // Preserve the existing initial-import boundary when there is no stored history yet.
        LocalDate start = coverage.isEmpty() ? LocalDate.of(2026,1,1) : coverage.firstKey();
        var dates = new LinkedHashSet<LocalDate>();
        // A seven-day lookback also catches provider corrections to apparently complete data.
        for(int i=0;i<7;i++) if(!today.minusDays(i).isBefore(start)) dates.add(today.minusDays(i));
        dates.add(today); dates.add(today.minusDays(1));
        for (LocalDate date = today.minusDays(7); !date.isBefore(start); date = date.minusDays(1)) {
            if (!Boolean.TRUE.equals(coverage.get(date))) dates.add(date);
        }
        return List.copyOf(dates);
    }

    @PreDestroy
    public void stop() { worker.shutdownNow(); }
}
