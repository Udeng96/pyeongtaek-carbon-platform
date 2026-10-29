package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionDaily;
import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionMonthly;
import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionDailyRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionHourlyRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionMonthlyRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PetlangCollectionSyncService {
    @org.springframework.beans.factory.annotation.Value("${app.preview.read-only:false}")
    private boolean readOnlyPreview;


    @Value("${petlang.base-url}")
    private String baseUrl;

    @Value("${petlang.api-key}")
    private String apiKey;

    @Value("${petlang.cumulative-from:2025-09-01}")
    private String cumulativeFrom = "2025-09-01";

    /** 초기 적재·보충이 거슬러 올라가는 첫 날. 수거 실적이 시작된 날이다. */
    @Value("${petlang.initial-from:2025-04-03}")
    private String initialFromValue = "2025-04-03";

    /** 한 날짜를 받은 뒤 다음 요청까지 쉬는 시간. 짧으면 제공처가 429 로 막는다. */
    @Value("${petlang.request-interval-ms:30000}")
    private long requestIntervalMs = 30000;

    /** 429 를 만났을 때 기다리는 시간. 이만큼 쉬고 같은 날짜를 다시 받는다. */
    @Value("${petlang.retry-wait-ms:60000}")
    private long retryWaitMs = 60000;

    /** 같은 날짜를 최대 몇 번까지 다시 받을지. 넘으면 그 날짜는 다음 복구로 넘긴다. */
    @Value("${petlang.max-retries:3}")
    private int maxRetries = 3;

    /** 구간 적재에서 못 받은 날짜를 적어 두는 파일. 그대로 다시 돌릴 수 있게 한 줄에 하나씩 쓴다. */
    @Value("${petlang.failed-log-path:petlang-failed.txt}")
    private String failedLogPath = "petlang-failed.txt";

    private final PetlangCollectionDailyRepository dailyRepo;
    private final PetlangCollectionMonthlyRepository monthlyRepo;
    private final RestClient.Builder restClientBuilder;
    private final ApiCallAuditService audit;
    private final PetlangCollectionHourlyRepository hourlyRepo;
    private final java.util.concurrent.atomic.AtomicBoolean hourlyRunning = new java.util.concurrent.atomic.AtomicBoolean();

    private final java.util.concurrent.atomic.AtomicBoolean recoveryRunning = new java.util.concurrent.atomic.AtomicBoolean();

    private RestClient restClient;

    /** 초기 적재 시작일 (설정 petlang.initial-from) */
    private LocalDate initialFrom() { return LocalDate.parse(initialFromValue); }

    /** 월별 초기 적재 마지막 월 — 이번 달까지. 상수로 박으면 달이 바뀔 때마다 고쳐야 한다. */
    private YearMonth monthlyLast() { return YearMonth.from(HomeYear.today()); }

    @PostConstruct
    public void init() {
        if (readOnlyPreview) return;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000);
        this.restClient = restClientBuilder
                .requestFactory(factory)
                .baseUrl(baseUrl)
                .defaultHeader("X-Partner-Key", apiKey)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();

        // 일별 스케줄은 전일치만 넣으므로 서버가 꺼져 있던 날은 빈다.
        // 기동을 막지 않도록 별도 스레드에서 빠진 날짜만 보충한다.
        Thread worker = new Thread(() -> {
            scheduledHourlySync();
            // Finalize yesterday even if an earlier partial daily row already exists.
            scheduledDailySync();
            try { backfillMissingDaily(); }
            catch (Exception e) { log.warn("[PetlangCollectionSync] 기동 보충 실패: {}", e.getMessage()); }
        }, "petlang-daily-backfill");
        worker.setDaemon(true);
        worker.start();
    }

    /** 적재되지 않은 수거일만 골라 보충한다 */

    /** 429 가 재시도까지 이어졌다는 신호. 받은 쪽은 남은 구간을 다음 복구로 넘기고 멈춘다. */
    private static final class RateLimitGaveUp extends RuntimeException {
        RateLimitGaveUp() { super(null, null, false, false); }
    }

    /**
     * 제공처 호출 한 건. 429 를 만나면 {@code retryWaitMs} 만큼 쉬고 같은 구간을 다시 받는다
     * (2026-10-06 제공처 요청). {@code maxRetries} 까지 해도 429 면 {@link RateLimitGaveUp} 을 던져
     * 호출한 쪽이 전체를 멈추게 한다 — 막히는 중에 다음 날짜를 계속 치지 않기 위해서다.
     *
     * @return 받아온 목록. 429 가 아닌 이유로 실패하면 null (그 구간만 건너뛴다)
     */
    private List<Map<String, Object>> fetchPaced(LocalDate from, LocalDate to, String label) {
        for (int attempt = 1; ; attempt++) {
            try {
                return fetchSummary(from, to);
            } catch (Exception e) {
                if (!isRateLimited(e)) {
                    log.warn("[PetlangCollectionSync] {} 실패 ({}): {}", label, from, e.getMessage());
                    return null;
                }
                if (attempt >= maxRetries) {
                    log.warn("[PetlangCollectionSync] {} — 429 가 {}번 이어져 중단. 남은 구간은 다음 복구에서 재시도 ({})",
                            label, attempt, from);
                    throw new RateLimitGaveUp();
                }
                log.info("[PetlangCollectionSync] {} — 429, {}초 뒤 재시도 ({}/{}) {}",
                        label, retryWaitMs / 1000, attempt, maxRetries, from);
                if (!sleep(retryWaitMs)) throw new RateLimitGaveUp();
            }
        }
    }

    /** 중단되면 false */
    private boolean sleep(long ms) {
        try {
            if (ms > 0) Thread.sleep(ms);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** 다음 요청까지 대기. 중단되면 false 를 돌려 호출한 쪽이 루프를 끝내게 한다. */
    /** 지금까지 걸린 시간으로 남은 시간을 어림한다. 진행 로그에만 쓴다. */
    private long remainingMinutes(Instant startedAt, long done, long total) {
        if (done <= 0) return 0;
        long elapsed = Duration.between(startedAt, Instant.now()).toMillis();
        return Duration.ofMillis(elapsed / done * Math.max(total - done, 0)).toMinutes();
    }

    private boolean pause() { return sleep(requestIntervalMs); }

    @Scheduled(cron = "0 10 2 * * *", zone = "Asia/Seoul")
    public void backfillMissingDaily() {
        if (!recoveryRunning.compareAndSet(false, true)) return;
        try { recoverMissingDaily(); }
        catch (Exception e) { log.warn("[PetlangCollectionSync] 일별 복구 실패, 다음 실행에서 재시도: {}", e.getMessage()); }
        finally { recoveryRunning.set(false); }
    }

    private void recoverMissingDaily() {
        LocalDate yesterday = HomeYear.today().minusDays(1);
        Set<LocalDate> loaded = new HashSet<>(dailyRepo.findDistinctCollectionDatesSince(initialFrom()));
        List<LocalDate> missing = initialFrom().datesUntil(yesterday.plusDays(1))
                .filter(d -> !loaded.contains(d))
                .toList();

        if (missing.isEmpty()) {
            log.info("[PetlangCollectionSync] 빠진 일별 데이터 없음");
            return;
        }
        log.info("[PetlangCollectionSync] 빠진 일별 데이터 {}일 보충 시작 ({} ~ {})",
                missing.size(), missing.get(0), missing.get(missing.size() - 1));

        int filled = 0;
        for (LocalDate date : missing) {
            try {
                List<Map<String, Object>> items = fetchPaced(date, date, "일별 보충");
                if (items != null) {
                    saveDaily(items, date);
                    filled++;
                }
            } catch (RateLimitGaveUp stop) {
                log.warn("[PetlangCollectionSync] 일별 보충 중단 — {}/{}일 완료", filled, missing.size());
                return;
            }
            if (!pause()) {
                log.warn("[PetlangCollectionSync] 일별 보충 중단 — {}/{}일 완료", filled, missing.size());
                return;
            }
        }
        log.info("[PetlangCollectionSync] 일별 데이터 보충 완료 — {}/{}일", filled, missing.size());
    }


    /**
     * 못 받은 날짜·달을 파일에 덧붙인다. 로그에 섞여 찾기 어렵다는 요청으로 따로 남긴다
     * (2026-10-06). 한 줄에 하나씩이라 그대로 꺼내 다시 돌릴 수 있다.
     *
     * <p>파일 쓰기가 실패해도 적재 결과에는 영향을 주지 않는다. 경고만 남긴다.
     */
    private void writeFailedLog(LocalDate from, LocalDate to,
                                List<LocalDate> failedDays, List<YearMonth> failedMonths) {
        if (failedDays.isEmpty() && failedMonths.isEmpty()) return;
        var line = new StringBuilder()
                .append("# ").append(LocalDateTime.now())
                .append(" 구간 적재 (").append(from).append(" ~ ").append(to).append(") — 실패 ")
                .append(failedDays.size()).append("일, ").append(failedMonths.size()).append("개월\n");
        failedDays.forEach(d -> line.append(d).append('\n'));
        failedMonths.forEach(m -> line.append(m).append('\n'));
        try {
            var path = java.nio.file.Path.of(failedLogPath);
            if (path.getParent() != null) java.nio.file.Files.createDirectories(path.getParent());
            java.nio.file.Files.writeString(path, line.toString(),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
            log.info("[PetlangCollectionSync] 실패 목록을 {} 에 기록했다", path.toAbsolutePath());
        } catch (Exception e) {
            log.warn("[PetlangCollectionSync] 실패 목록 파일 기록 실패 ({}): {}", failedLogPath, e.getMessage());
        }
    }

    // ─── 지정 구간 재적재 (일별 + 그 구간이 걸친 월별) ────────────────────────

    /**
     * 날짜를 지정해 다시 받는다. 초기 적재와 달리 <b>실패해도 멈추지 않고 끝까지 간다</b>
     * (2026-10-06 사용자 결정). 못 받은 날짜는 모아서 로그와 응답에 남기므로 그 날짜만 다시 돌리면 된다.
     *
     * <p>일별을 받은 뒤 구간이 걸친 달의 월별 집계도 같이 갱신한다.
     * 일별만 고치면 월별이 옛 값으로 남아 화면 숫자가 어긋나기 때문이다.
     */
    public Map<String, Object> syncRange(LocalDate from, LocalDate to) {
        var failedDays = new ArrayList<LocalDate>();
        int savedDays = 0;

        // 수백 일을 몇 시간에 걸쳐 도는 작업이라, 어디까지 갔는지 로그로 볼 수 있어야 한다.
        long totalDays = ChronoUnit.DAYS.between(from, to) + 1;
        long doneDays = 0;
        Instant startedAt = Instant.now();

        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            try {
                List<Map<String, Object>> items = fetchPaced(date, date, "구간 일별 적재");
                if (items != null) {
                    saveDaily(items, date);
                    savedDays++;
                    log.info("[PetlangCollectionSync] 구간 일별 적재 {} — {}건 ({}/{}일, 남은 시간 약 {}분)",
                            date, items.size(), ++doneDays, totalDays,
                            remainingMinutes(startedAt, doneDays, totalDays));
                } else {
                    failedDays.add(date);
                    doneDays++;
                }
            } catch (RateLimitGaveUp stop) {
                // 초기 적재와 달리 여기서는 멈추지 않는다. 이 날짜만 실패로 남기고 다음으로 간다.
                failedDays.add(date);
                doneDays++;
            }
            if (!pause()) {
                log.warn("[PetlangCollectionSync] 구간 적재 중단됨 — {} 까지 처리", date);
                break;
            }
        }
        log.info("[PetlangCollectionSync] 구간 일별 적재 끝 — 성공 {}일 / 실패 {}일", savedDays, failedDays.size());

        var failedMonths = new ArrayList<YearMonth>();
        int savedMonths = 0;
        YearMonth last = YearMonth.from(to);
        long totalMonths = ChronoUnit.MONTHS.between(YearMonth.from(from), last) + 1;
        long doneMonths = 0;
        for (YearMonth month = YearMonth.from(from); !month.isAfter(last); month = month.plusMonths(1)) {
            try {
                List<Map<String, Object>> items =
                        fetchPaced(month.atDay(1), month.atEndOfMonth(), "구간 월별 적재");
                if (items != null) {
                    saveMonthly(items, month);
                    savedMonths++;
                    log.info("[PetlangCollectionSync] 구간 월별 적재 {} — {}건 ({}/{}개월)",
                            month, items.size(), ++doneMonths, totalMonths);
                } else {
                    failedMonths.add(month);
                    doneMonths++;
                }
            } catch (RateLimitGaveUp stop) {
                failedMonths.add(month);
                doneMonths++;
            }
            if (!pause()) {
                log.warn("[PetlangCollectionSync] 구간 월별 적재 중단됨 — {} 까지 처리", month);
                break;
            }
        }

        if (failedDays.isEmpty() && failedMonths.isEmpty()) {
            log.info("[PetlangCollectionSync] 구간 적재 완료 ({} ~ {}) — 일별 {}일, 월별 {}개월 전부 성공",
                    from, to, savedDays, savedMonths);
        } else {
            log.warn("[PetlangCollectionSync] 구간 적재 완료 ({} ~ {}) — 일별 성공 {}일 / 실패 {}일, 월별 성공 {}개월 / 실패 {}개월",
                    from, to, savedDays, failedDays.size(), savedMonths, failedMonths.size());
            if (!failedDays.isEmpty())
                log.warn("[PetlangCollectionSync] 실패한 날짜 ({}일): {}", failedDays.size(), failedDays);
            if (!failedMonths.isEmpty())
                log.warn("[PetlangCollectionSync] 실패한 달 ({}개월): {}", failedMonths.size(), failedMonths);
        }
        writeFailedLog(from, to, failedDays, failedMonths);

        var result = new LinkedHashMap<String, Object>();
        result.put("from", from.toString());
        result.put("to", to.toString());
        result.put("savedDays", savedDays);
        result.put("failedDays", failedDays.stream().map(LocalDate::toString).toList());
        result.put("savedMonths", savedMonths);
        result.put("failedMonths", failedMonths.stream().map(YearMonth::toString).toList());
        if (!failedDays.isEmpty() || !failedMonths.isEmpty())
            result.put("failedLogPath", java.nio.file.Path.of(failedLogPath).toAbsolutePath().toString());
        return result;
    }

    // ─── 초기 일별 적재 (초기 적재 시작일 ~ 어제) ────────────────────────────

    public void initialSyncDaily() {
        LocalDate from = initialFrom();
        LocalDate yesterday = HomeYear.today().minusDays(1);

        long total = 0;
        LocalDate date = from;
        while (!date.isAfter(yesterday)) {
            try {
                List<Map<String, Object>> items = fetchPaced(date, date, "일별 초기 적재");
                if (items != null) {
                    saveDaily(items, date);
                    total += items.size();
                }
            } catch (RateLimitGaveUp stop) {
                log.warn("[PetlangCollectionSync] 일별 초기 적재 중단 — {}건까지 완료 ({} 에서 멈춤)", total, date);
                return;
            }
            if (!pause()) {
                log.warn("[PetlangCollectionSync] 일별 초기 적재 중단 — {}건까지 완료 ({} 에서 멈춤)", total, date);
                return;
            }
            date = date.plusDays(1);
        }
        log.info("[PetlangCollectionSync] 일별 초기 적재 완료 — {}건", total);
    }

    // ─── 초기 월별 적재 (초기 적재 시작월 ~ 이번 달) ─────────────────────────

    public void initialSyncMonthly() {
        YearMonth current = YearMonth.from(initialFrom());
        long total = 0;

        while (!current.isAfter(monthlyLast())) {
            try {
                List<Map<String, Object>> items =
                        fetchPaced(current.atDay(1), current.atEndOfMonth(), "월별 초기 적재");
                if (items != null) {
                    saveMonthly(items, current);
                    total += items.size();
                }
            } catch (RateLimitGaveUp stop) {
                log.warn("[PetlangCollectionSync] 월별 초기 적재 중단 — {}건까지 완료 ({} 에서 멈춤)", total, current);
                return;
            }
            if (!pause()) {
                log.warn("[PetlangCollectionSync] 월별 초기 적재 중단 — {}건까지 완료 ({} 에서 멈춤)", total, current);
                return;
            }
            current = current.plusMonths(1);
        }
        log.info("[PetlangCollectionSync] 월별 초기 적재 완료 — {}건", total);
    }

    // ─── 스케줄: 매일 새벽 1시 — 전날 일별 데이터 저장 ──────────────────────

    @Scheduled(cron = "0 0 1 * * *", zone = "Asia/Seoul")
    @Transactional
    public void scheduledDailySync() {
        LocalDate yesterday = HomeYear.today().minusDays(1);
        log.info("[PetlangCollectionSync] 일별 스케줄 동기화 시작 ({})", yesterday);
        try {
            List<Map<String, Object>> items = fetchSummary(yesterday, yesterday);
            if (items != null) {
                saveDaily(items, yesterday);
                log.info("[PetlangCollectionSync] 일별 스케줄 동기화 완료 — {}건", items.size());
            }
        } catch (Exception e) {
            log.error("[PetlangCollectionSync] 일별 스케줄 동기화 실패: {}", e.getMessage(), e);
        }
    }

    // ─── 스케줄: 매월 1일 새벽 1시 — 전월 월별 데이터 저장 ──────────────────

    @Scheduled(cron = "0 0 1 1 * *")
    @Transactional
    public void scheduledMonthlySync() {
        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        log.info("[PetlangCollectionSync] 월별 스케줄 동기화 시작 ({})", lastMonth);
        try {
            LocalDate from = lastMonth.atDay(1);
            LocalDate to = lastMonth.atEndOfMonth();
            List<Map<String, Object>> items = fetchSummary(from, to);
            if (items != null) {
                saveMonthly(items, lastMonth);
                log.info("[PetlangCollectionSync] 월별 스케줄 동기화 완료 — {}건", items.size());
            }
        } catch (Exception e) {
            log.error("[PetlangCollectionSync] 월별 스케줄 동기화 실패: {}", e.getMessage(), e);
        }
    }

    // 홈·통계 연간은 해당 연도에 저장된 월자료만 합산한다. 시간·일자료로 보충하지 않는다.
    public Map<String, Object> getYearlyTotalStats() { return getYearlyTotalStats(null); }

    @Transactional(readOnly = true)
    public Map<String, Object> getYearlyTotalStats(Integer requestedYear) {
        LocalDate today = HomeYear.today();
        int year = HomeYear.resolve(requestedYear, today);
        LocalDate from = LocalDate.of(year, 1, 1);
        Map<String, Object> totals = monthlyRepo.totals(year + "01", year + "12");
        long records = ((Number) totals.get("records")).longValue();
        long weightG = ((Number) totals.get("weight_g")).longValue();
        Object synced = totals.get("last_synced_at");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("year", year);
        result.put("totalQuantity", ((Number) totals.get("quantity")).longValue());
        result.put("totalWeightKg", PetCollectionCalculation.weightKg(weightG).doubleValue());
        result.put("co2Reduction", totals.get("carbon_reduction_tco2eq"));
        result.put("lastSyncedAt", synced instanceof java.sql.Timestamp ts ? ts.toLocalDateTime() : synced);
        result.put("source", "DB");
        result.put("status", records == 0 ? "NO_DATA" : "STORED");
        result.put("aggregation", "STORED_MONTHLY_SUM");
        result.put("fromDate", from);
        result.put("toDate", totals.get("last_month") == null ? null
                : YearMonth.parse(totals.get("last_month").toString(), java.time.format.DateTimeFormatter.ofPattern("yyyyMM")).atEndOfMonth());
        return result;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    public void scheduledHourlySync() {
        if (!hourlyRunning.compareAndSet(false, true)) {
            log.info("[PetlangCollectionSync] 시간별 적재 실행 중 — 중복 실행 생략");
            return;
        }
        try {
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    LocalDateTime observedAt = LocalDateTime.now(java.time.ZoneId.of("Asia/Seoul"));
                    var items = fetchHourlySummary(observedAt.toLocalDate(), attempt);
                    var snapshots = validateSnapshots(items);
                    // An empty/partial response must never delete devices already stored.
                    hourlyRepo.saveSnapshots(snapshots, observedAt);
                    log.info("[PetlangCollectionSync] 시간별 누적 스냅샷 적재 완료 — {}건", snapshots.size());
                    return;
                } catch (Exception e) {
                    if (isRateLimited(e)) {
                        log.warn("[PetlangCollectionSync] API 요청 제한(429) — 즉시 재시도 중단, 기존 DB 유지 후 다음 시간별 스케줄에서 재시도");
                        return;
                    }
                    log.warn("[PetlangCollectionSync] 시간별 적재 실패 ({}/3), 기존 DB 유지: {}", attempt, e.getMessage());
                    if (attempt < 3) {
                        try { Thread.sleep(attempt * 1000L); }
                        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
                    }
                }
            }
        } finally { hourlyRunning.set(false); }
    }

    public Map<String, Object> getHourlyStats(LocalDate date) {
        return Map.of("date", date, "aggregation", "DAY_CUMULATIVE_SNAPSHOT",
                "items", hourlyRepo.findByDate(date));
    }

    private List<PetlangCollectionHourlyRepository.Snapshot>
            validateSnapshots(List<Map<String, Object>> items) {
        if (items == null) throw new IllegalArgumentException("Missing collection-summary content");
        var seen = new HashSet<String>();
        return items.stream().map(item -> {
            String code = str(item, "machineCode");
            if (code == null || code.isBlank() || code.length() > 50 || !seen.add(code))
                throw new IllegalArgumentException("Invalid or duplicate machineCode");
            return new PetlangCollectionHourlyRepository.Snapshot(
                    code, validTotal(item.get("totalQuantity")), validTotal(item.get("totalWeight")));
        }).toList();
    }

    private long validTotal(Object value) {
        if (!(value instanceof Number)) throw new IllegalArgumentException("Missing collection total");
        long total = new java.math.BigDecimal(value.toString()).longValueExact();
        if (total < 0) throw new IllegalArgumentException("Negative collection total");
        return total;
    }

    // Keep the existing facility response contract; reads never call the provider.
    @Transactional(readOnly = true)
    public Map<String, Object> getLiveStats(String machineCode) {
        LocalDate today = HomeYear.today();
        var todayTotals = hourlyRepo.totalsForMachine(machineCode, today, today);
        var cumulative = hourlyRepo.totalsForMachine(machineCode, LocalDate.parse(cumulativeFrom), today);
        boolean hasToday = ((Number) todayTotals.get("records")).longValue() > 0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("machineCode", machineCode);
        result.put("todayQuantity", hasToday ? ((Number) todayTotals.get("quantity")).longValue() : null);
        result.put("todayWeight", hasToday ? ((Number) todayTotals.get("weight_g")).longValue() : null);
        result.put("cumulativeQuantity", ((Number) cumulative.get("quantity")).longValue());
        return result;
    }

    private static boolean isRateLimited(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof org.springframework.web.client.RestClientResponseException response
                    && response.getStatusCode().value() == 429) return true;
        }
        return false;
    }

    // ─── 내부 헬퍼 ───────────────────────────────────────────────────────────

    private List<Map<String, Object>> fetchHourlySummary(LocalDate date, int attempt) {
        var body = audit.fetch(new ApiCallAuditService.Call("PET_COLLECTION_HO", "g4.petlang_collection_hourly",
                baseUrl + "/api/partner/v1/collection-summary",
                Map.of("from", date.toString(), "to", date.toString()), attempt),
                () -> restClient.get().uri("/api/partner/v1/collection-summary?from={from}&to={to}", date, date)
                        .retrieve().toEntity(new ParameterizedTypeReference<Map<String, Object>>() {}),
                response -> validateSnapshots(summaryContent(response)).size());
        return summaryContent(body);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> summaryContent(Map<String, Object> body) {
        if (body == null || !(body.get("data") instanceof Map<?, ?> data)) return null;
        if (!(data.get("content") instanceof List<?> content)) return null;
        return (List<Map<String, Object>>) content;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetchSummary(LocalDate from, LocalDate to) {
        String path = "/api/partner/v1/collection-summary?from={from}&to={to}";
        Map<String, Object> body = restClient.get()
                .uri(path, from.toString(), to.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        if (body == null) return null;
        Object data = body.get("data");
        if (!(data instanceof Map<?, ?> dataMap)) return null;
        Object content = dataMap.get("content");
        if (!(content instanceof List<?>)) return null;
        return (List<Map<String, Object>>) content;
    }

    private void saveDaily(List<Map<String, Object>> items, LocalDate date) {
        LocalDateTime now = LocalDateTime.now(java.time.ZoneId.of("Asia/Seoul"));
        List<PetlangCollectionDaily> entities = validateSnapshots(items).stream().map(m -> PetlangCollectionDaily.builder()
                .machineCode(m.machineCode()).collectionDate(date)
                .totalQuantity(Math.toIntExact(m.quantity())).totalWeight(Math.toIntExact(m.weightG()))
                .syncedAt(now).build()).toList();
        dailyRepo.saveAll(entities);
    }

    private void saveMonthly(List<Map<String, Object>> items, YearMonth ym) {
        LocalDateTime now = LocalDateTime.now();
        String yearMonth = ym.format(DateTimeFormatter.ofPattern("yyyyMM"));
        List<PetlangCollectionMonthly> entities = items.stream().map(m -> PetlangCollectionMonthly.builder()
                .machineCode(str(m, "machineCode"))
                .collectionYearMonth(yearMonth)
                .totalQuantity(toInt(m, "totalQuantity"))
                .totalWeight(toInt(m, "totalWeight"))
                .syncedAt(now)
                .build()
        ).toList();
        monthlyRepo.saveAll(entities);
    }

    private String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v != null ? v.toString() : null;
    }

    private Integer toInt(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) return 0;
        return ((Number) v).intValue();
    }
}
