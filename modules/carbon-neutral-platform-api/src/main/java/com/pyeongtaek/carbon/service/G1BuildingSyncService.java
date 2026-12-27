package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.entity.bems.*;
import com.pyeongtaek.carbon.entity.krems.*;
import com.pyeongtaek.carbon.enums.BemsType;
import com.pyeongtaek.carbon.enums.Period;
import com.pyeongtaek.carbon.repository.bems.*;
import com.pyeongtaek.carbon.repository.krems.*;
import com.pyeongtaek.carbon.utils.PtscClient;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
public class G1BuildingSyncService {
    @org.springframework.beans.factory.annotation.Value("${app.preview.read-only:false}")
    private boolean readOnlyPreview;


    private static final int PAGE_SIZE = 200;
    private static final int MAX_PAGES = 100;
    private static final java.util.regex.Pattern PYEONGTAEK =
            java.util.regex.Pattern.compile("(^|\\s)평택시(\\s|$)");

    /** 월별 적재 시작 월 */
    private static final YearMonth MONTHLY_FROM = YearMonth.of(2026, 1);

    private final PtscClient ptscClient;
    private final SolarHourlyIngestionService solarHourlyIngestion;

    private final BemsComplexRepository bemsComplexRepo;
    private final BemsElectricPriceRepository bemsElectricPriceRepo;
    private final BemsStatHourlyRepository bemsStatHourlyRepo;
    private final BemsStatDailyRepository bemsStatDailyRepo;
    private final BemsStatMonthlyRepository bemsStatMonthlyRepo;

    private final KremsPlantRepository kremsPlantRepo;
    private final KremsStatHourlyRepository kremsStatHourlyRepo;
    private final KremsStatDailyRepository kremsStatDailyRepo;
    private final KremsStatMonthlyRepository kremsStatMonthlyRepo;

    // 서버가 꺼져 있던 달은 매일 01시 스케줄이 메꿔주지 않는다.
    // 기동을 막지 않도록 별도 스레드에서 빠진 달만 보충한다.
    private final java.util.concurrent.atomic.AtomicBoolean recoveryRunning = new java.util.concurrent.atomic.AtomicBoolean();

    @PostConstruct
    @Scheduled(cron = "0 0 2 * * *")
    public void init() {
        if (readOnlyPreview) return;
        if (!recoveryRunning.compareAndSet(false, true)) return;
        Thread worker = new Thread(() -> {
            try { refreshOnStartup(); }
            finally { recoveryRunning.set(false); }
        }, "g1-startup-refresh");
        worker.setDaemon(true);
        worker.start();
    }

    /** 전일 확정 스케줄을 놓쳤어도 건물 지표의 비교 기간부터 복구한다. */
    void refreshOnStartup() {
        LocalDate today = LocalDate.now();
        log.info("[G1BuildingSync] 시작 시 BEMS 오늘·전일 hourly 갱신 시작");
        for (LocalDate date : List.of(today.minusDays(1), today)) {
            for (BemsType type : BemsType.values()) {
                syncBemsStatHourly(date.format(DateTimeFormatter.BASIC_ISO_DATE), type.getCode());
            }
        }
        log.info("[G1BuildingSync] 시작 시 BEMS 오늘·전일 hourly 갱신 완료");
        backfillMissingMonthly();
        replayBemsHistory(today);
    }

    /** 최초 적재일부터 재조회: 중단 중 빠진 날짜와 뒤늦게 수정된 0/null 모두 복구한다. */
    void replayBemsHistory(LocalDate today) {
        String first = bemsStatHourlyRepo.findFirstValDate();
        if (first == null) return;
        LocalDate start = LocalDate.parse(first, DateTimeFormatter.BASIC_ISO_DATE);
        if (!start.isBefore(today.minusDays(1))) return;
        log.info("[G1BuildingSync] BEMS 이력 재조회 시작: {} ~ {} (상세 진행은 DEBUG/통신 이력 DB)", start, today.minusDays(2));
        for (LocalDate day = start; day.isBefore(today.minusDays(1)); day = day.plusDays(1)) {
            for (BemsType type : BemsType.values()) {
                syncBemsStatHourly(day.format(DateTimeFormatter.BASIC_ISO_DATE), type.getCode());
            }
        }
        log.info("[G1BuildingSync] BEMS 이력 재조회 완료: {} ~ {}", start, today.minusDays(2));
    }

    /** 에너지 자립률이 쓰는 월별 두 테이블에서 빠진 달을 채운다. 당월은 계속 자라므로 항상 갱신한다. */
    void backfillMissingMonthly() {
        YearMonth current = YearMonth.now();
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyyMM");

        Set<YearMonth> kremsLoaded = kremsStatMonthlyRepo.findDistinctSumDt().stream()
                .map(YearMonth::from).collect(Collectors.toSet());
        Set<String> bemsLoaded = new HashSet<>(bemsStatMonthlyRepo.findDistinctMonthAndType());

        int krems = 0, bems = 0;
        for (YearMonth ym = MONTHLY_FROM; !ym.isAfter(current); ym = ym.plusMonths(1)) {
            String monthStr = ym.format(monthFmt);
            boolean isCurrent = ym.equals(current);

            if (isCurrent || !kremsLoaded.contains(ym)) {
                syncKremsStatMonthly(monthStr);
                krems++;
            }
            for (BemsType type : BemsType.values()) {
                if (isCurrent || !bemsLoaded.contains(monthStr + ":" + type.getCode())) {
                    syncBemsStatMonthly(monthStr, type.getCode());
                    bems++;
                }
            }
        }
        log.info("[G1BuildingSync] 월별 보충 완료 — krems {}건, bems {}건", krems, bems);
    }

    // ── 스케줄: 매 정시 — hourly 데이터만 ───────────────────────
    @Scheduled(cron = "0 0 * * * *")
    public void scheduledHourlySync() {
        log.info("[G1BuildingSync] hourly 동기화 시작");
        syncHourly();
        log.info("[G1BuildingSync] hourly 동기화 완료");
    }

    // ── 스케줄: 매일 새벽 1시 — daily/monthly/마스터 ────────────
    @Scheduled(cron = "0 0 1 * * *")
    public void scheduledDailySync() {
        log.info("[G1BuildingSync] daily 동기화 시작");
        syncDaily();
        log.info("[G1BuildingSync] daily 동기화 완료");
    }

    /** hourly 싱크: BEMS 오늘, KREMS 전일 확정분과 오늘 수신분. */
    public void syncHourly() {
        String todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String yesterdayHour00 = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "00";

        for (BemsType type : BemsType.values()) {
            syncBemsStatHourly(todayStr, type.getCode());
        }
        syncKremsStatHourly(yesterdayHour00);
        syncKremsStatHourly(todayStr + "00");
    }

    /** daily 싱크: 마스터·전일 daily/monthly 집계 */
    public void syncDaily() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String yesterdayStr = yesterday.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String monthStr = today.format(DateTimeFormatter.ofPattern("yyyyMM"));

        syncBemsComplex();
        syncBemsElectricPrice(yesterdayStr);

        for (BemsType type : BemsType.values()) {
            syncBemsStatHourly(yesterdayStr, type.getCode()); // 전일 hourly 최종 확정
            syncBemsStatDaily(yesterdayStr, type.getCode());
            syncBemsStatMonthly(monthStr, type.getCode());
        }

        syncKremsPlant();
        syncKremsStatDaily(yesterdayStr);
        syncKremsStatMonthly(monthStr);
    }

    /** 전체 동기화 (수동 호출용) */
    public void syncAll() {
        syncHourly();
        syncDaily();
    }

    /** 초기 일괄 동기화: 2026-01-01 ~ 오늘 전체 범위 (BEMS + KREMS) */
    public void syncInitialRange() {
        log.info("[G1BuildingSync] 초기 일괄 동기화 시작 (BEMS + KREMS)");
        syncBemsInitialRange();
        syncKremsInitialRange();
        log.info("[G1BuildingSync] 초기 일괄 동기화 완료");
    }

    /** BEMS 초기 일괄 동기화: 2026-01-01 ~ 오늘 */
    public void syncBemsInitialRange() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.now();
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("yyyyMMdd");
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyyMM");

        log.info("[G1BuildingSync] BEMS 초기 일괄 동기화 시작: {} ~ {}", from, to);

        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            String dateStr = date.format(dayFmt);
            for (BemsType type : BemsType.values()) {
                syncBemsStatHourly(dateStr, type.getCode());
                syncBemsStatDaily(dateStr, type.getCode());
            }
        }

        YearMonth fromMonth = YearMonth.of(2026, 1);
        YearMonth toMonth = YearMonth.now();
        for (YearMonth ym = fromMonth; !ym.isAfter(toMonth); ym = ym.plusMonths(1)) {
            String monthStr = ym.format(monthFmt);
            for (BemsType type : BemsType.values()) {
                syncBemsStatMonthly(monthStr, type.getCode());
            }
        }

        log.info("[G1BuildingSync] BEMS 초기 일괄 동기화 완료");
    }

    /** KREMS 초기 일괄 동기화: 2026-01-01 ~ 오늘 */
    public void syncKremsInitialRange() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.now();
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("yyyyMMdd");
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyyMM");

        log.info("[G1BuildingSync] KREMS 초기 일괄 동기화 시작: {} ~ {}", from, to);

        syncKremsPlant();

        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            syncKremsStatHourly(date.format(dayFmt) + "00");
        }

        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            syncKremsStatDaily(date.format(dayFmt));
        }

        YearMonth fromMonth = YearMonth.of(2026, 1);
        YearMonth toMonth = YearMonth.now();
        for (YearMonth ym = fromMonth; !ym.isAfter(toMonth); ym = ym.plusMonths(1)) {
            syncKremsStatMonthly(ym.format(monthFmt));
        }

        log.info("[G1BuildingSync] KREMS 초기 일괄 동기화 완료");
    }

    private static long countPyeongtaek(List<String> addrs) {
        return addrs.stream().filter(a -> a != null && PYEONGTAEK.matcher(a).find()).count();
    }

    // ── 페이지네이션 헬퍼 ─────────────────────────────────────
    private <T> List<T> fetchAllPages(Function<Integer, PagedResult<T>> fetcher) {
        return fetchAllPages(fetcher, 1);
    }

    private <T> List<T> fetchAllPages(Function<Integer, PagedResult<T>> fetcher, int startPage) {
        List<T> all = new ArrayList<>();
        int pageNo = startPage;
        while (true) {
            PagedResult<T> page = fetcher.apply(pageNo);
            if (page == null || page.getList() == null || page.getList().isEmpty()) break;
            all.addAll(page.getList());
            if (all.size() >= page.getTotalCnt()) break;
            if (++pageNo - startPage >= MAX_PAGES) {
                throw new IllegalStateException("페이지 상한 %d 초과 — 제공처 totalCnt 확인 필요 (받은 %d건 / totalCnt %d)"
                        .formatted(MAX_PAGES, all.size(), page.getTotalCnt()));
            }
        }
        return all;
    }

    // ── BEMS Complex ──────────────────────────────────────────
    @Transactional
    public void syncBemsComplex() {
        try {
            List<com.pyeongtaek.carbon.dto.bems.ResComplex> fetched =
                    fetchAllPages(p -> ptscClient.getComplex(p, PAGE_SIZE));
            if (fetched.isEmpty()) {
                log.warn("[G1BuildingSync] bems_complex API 응답 0건 — 기존 데이터 유지");
                return;
            }
            List<BemsComplex> entities = fetched.stream()
                    .map(r -> BemsComplex.builder()
                            .complexCode(r.getComplexCodePk())
                            .name(r.getName())
                            .addr(r.getAddr())
                            .lat(toBigDecimal(r.getLat()))
                            .lon(toBigDecimal(r.getLon()))
                            .area(toBigDecimal(r.getArea()))
                            .syncedAt(LocalDateTime.now())
                            .build())
                    .toList();
            long pyeongtaek = countPyeongtaek(entities.stream().map(BemsComplex::getAddr).toList());
            if (pyeongtaek == 0 && bemsComplexRepo.count() > 0) {
                log.error("[G1BuildingSync] bems_complex 응답 {}건에 평택시 단지가 없어 교체하지 않는다 — 기존 유지",
                        entities.size());
                return;
            }
            bemsComplexRepo.deleteAllInBatch();
            bemsComplexRepo.saveAll(entities);
            log.debug("[G1BuildingSync] bems_complex 동기화 완료: {}건 (평택 {}건)", entities.size(), pyeongtaek);
        } catch (Exception e) {
            log.error("[G1BuildingSync] bems_complex 실패: {}", e.getMessage());
        }
    }

    // ── BEMS Electric Price ───────────────────────────────────
    @Transactional
    public void syncBemsElectricPrice(String searchDate) {
        try {
            List<Map<String, Object>> fetched =
                    fetchAllPages(p -> ptscClient.getElectricPrice(searchDate, p, PAGE_SIZE));
            List<BemsElectricPrice> entities = fetched.stream()
                    .map(m -> BemsElectricPrice.builder()
                            .type(str(m.get("type")))
                            .power(str(m.get("power")))
                            .volt(str(m.get("volt")))
                            .selectType(str(m.get("select")))
                            .season(str(m.get("season")))
                            .section(toInt(m.get("section")))
                            .level(toInt(m.get("level")))
                            .defaultPrice(toBigDecimal(m.get("default_price")))
                            .unitCost(toBigDecimal(m.get("unit_cost")))
                            .syncedAt(LocalDateTime.now())
                            .build())
                    .toList();
            bemsElectricPriceRepo.deleteAllInBatch();
            bemsElectricPriceRepo.saveAll(entities);
            log.debug("[G1BuildingSync] bems_electric_price 동기화 완료: {}건", entities.size());
        } catch (Exception e) {
            log.error("[G1BuildingSync] bems_electric_price 실패: {}", e.getMessage());
        }
    }

    // ── BEMS Stat Hourly ──────────────────────────────────────
    @Transactional
    public synchronized void syncBemsStatHourly(String valDate, String statType) {
        try {
            List<Map<String, Object>> fetched =
                    fetchAllPages(p -> ptscClient.getBemsStats(Period.HO.getCode(), statType, valDate, p, PAGE_SIZE));
            if (fetched.isEmpty()) {
                log.warn("[G1BuildingSync] bems_stat_hourly [{}][{}] API 응답 0건 — 기존 데이터 유지", statType, valDate);
                return;
            }
            List<BemsStatHourly> entities = fetched.stream()
                    .map(m -> BemsStatHourly.builder()
                            .complexCode(str(m.get("complex_code")))
                            .valDate(str(m.get("val_date")))
                            .statType(statType)
                            .val0(toBigDecimal(m.get("val_0")))   .val1(toBigDecimal(m.get("val_1")))
                            .val2(toBigDecimal(m.get("val_2")))   .val3(toBigDecimal(m.get("val_3")))
                            .val4(toBigDecimal(m.get("val_4")))   .val5(toBigDecimal(m.get("val_5")))
                            .val6(toBigDecimal(m.get("val_6")))   .val7(toBigDecimal(m.get("val_7")))
                            .val8(toBigDecimal(m.get("val_8")))   .val9(toBigDecimal(m.get("val_9")))
                            .val10(toBigDecimal(m.get("val_10"))) .val11(toBigDecimal(m.get("val_11")))
                            .val12(toBigDecimal(m.get("val_12"))) .val13(toBigDecimal(m.get("val_13")))
                            .val14(toBigDecimal(m.get("val_14"))) .val15(toBigDecimal(m.get("val_15")))
                            .val16(toBigDecimal(m.get("val_16"))) .val17(toBigDecimal(m.get("val_17")))
                            .val18(toBigDecimal(m.get("val_18"))) .val19(toBigDecimal(m.get("val_19")))
                            .val20(toBigDecimal(m.get("val_20"))) .val21(toBigDecimal(m.get("val_21")))
                            .val22(toBigDecimal(m.get("val_22"))) .val23(toBigDecimal(m.get("val_23")))
                            .syncedAt(LocalDateTime.now())
                            .build())
                    .toList();
            var previous = bemsStatHourlyRepo.findByValDateAndStatType(valDate, statType).stream()
                    .collect(Collectors.toMap(BemsStatHourly::getComplexCode, Function.identity()));
            for (var entity : entities) {
                var old = previous.get(entity.getComplexCode());
                if (old != null) preserveMissingHourlyValues(entity, old);
            }
            // saveAll의 단일 트랜잭션으로 갱신. 응답에서 빠진 건물/시간은 삭제하지 않는다.
            bemsStatHourlyRepo.saveAll(entities);
            log.debug("[G1BuildingSync] bems_stat_hourly [{}][{}] 완료: {}건", statType, valDate, entities.size());
        } catch (Exception e) {
            log.error("[G1BuildingSync] bems_stat_hourly [{}][{}] 실패: {}", statType, valDate, e.getMessage());
        }
    }

    static void preserveMissingHourlyValues(BemsStatHourly next, BemsStatHourly old) {
        next.setId(old.getId());
        if (next.getVal0() == null) next.setVal0(old.getVal0());
        if (next.getVal1() == null) next.setVal1(old.getVal1());
        if (next.getVal2() == null) next.setVal2(old.getVal2());
        if (next.getVal3() == null) next.setVal3(old.getVal3());
        if (next.getVal4() == null) next.setVal4(old.getVal4());
        if (next.getVal5() == null) next.setVal5(old.getVal5());
        if (next.getVal6() == null) next.setVal6(old.getVal6());
        if (next.getVal7() == null) next.setVal7(old.getVal7());
        if (next.getVal8() == null) next.setVal8(old.getVal8());
        if (next.getVal9() == null) next.setVal9(old.getVal9());
        if (next.getVal10() == null) next.setVal10(old.getVal10());
        if (next.getVal11() == null) next.setVal11(old.getVal11());
        if (next.getVal12() == null) next.setVal12(old.getVal12());
        if (next.getVal13() == null) next.setVal13(old.getVal13());
        if (next.getVal14() == null) next.setVal14(old.getVal14());
        if (next.getVal15() == null) next.setVal15(old.getVal15());
        if (next.getVal16() == null) next.setVal16(old.getVal16());
        if (next.getVal17() == null) next.setVal17(old.getVal17());
        if (next.getVal18() == null) next.setVal18(old.getVal18());
        if (next.getVal19() == null) next.setVal19(old.getVal19());
        if (next.getVal20() == null) next.setVal20(old.getVal20());
        if (next.getVal21() == null) next.setVal21(old.getVal21());
        if (next.getVal22() == null) next.setVal22(old.getVal22());
        if (next.getVal23() == null) next.setVal23(old.getVal23());
    }

    // ── BEMS Stat Daily ───────────────────────────────────────
    @Transactional
    public void syncBemsStatDaily(String valDate, String statType) {
        try {
            List<Map<String, Object>> fetched =
                    fetchAllPages(p -> ptscClient.getBemsStats(Period.DA.getCode(), statType, valDate, p, PAGE_SIZE));
            if (fetched.isEmpty()) {
                log.warn("[G1BuildingSync] bems_stat_daily [{}][{}] API 응답 0건 — 기존 데이터 유지", statType, valDate);
                return;
            }
            List<BemsStatDaily> entities = fetched.stream()
                    .map(m -> BemsStatDaily.builder()
                            .complexCode(str(m.get("complex_code")))
                            .valDate(str(m.get("val_date")))
                            .statType(statType)
                            .val(toBigDecimal(m.get("val")))
                            .syncedAt(LocalDateTime.now())
                            .build())
                    .toList();
            bemsStatDailyRepo.deleteByValDateAndStatType(valDate, statType);
            bemsStatDailyRepo.saveAll(entities);
            log.debug("[G1BuildingSync] bems_stat_daily [{}][{}] 완료: {}건", statType, valDate, entities.size());
        } catch (Exception e) {
            log.error("[G1BuildingSync] bems_stat_daily [{}][{}] 실패: {}", statType, valDate, e.getMessage());
        }
    }

    // ── BEMS Stat Monthly ─────────────────────────────────────
    @Transactional
    public void syncBemsStatMonthly(String valDate, String statType) {
        try {
            List<Map<String, Object>> fetched =
                    fetchAllPages(p -> ptscClient.getBemsStats(Period.MO.getCode(), statType, valDate, p, PAGE_SIZE));
            if (fetched.isEmpty()) {
                log.warn("[G1BuildingSync] bems_stat_monthly [{}][{}] API 응답 0건 — 기존 데이터 유지", statType, valDate);
                return;
            }
            List<BemsStatMonthly> entities = fetched.stream()
                    .map(m -> BemsStatMonthly.builder()
                            .complexCode(str(m.get("complex_code")))
                            .valDate(str(m.get("val_date")))
                            .statType(statType)
                            .val(toBigDecimal(m.get("val")))
                            .syncedAt(LocalDateTime.now())
                            .build())
                    .toList();
            bemsStatMonthlyRepo.deleteByValDateAndStatType(valDate, statType);
            bemsStatMonthlyRepo.saveAll(entities);
            log.debug("[G1BuildingSync] bems_stat_monthly [{}][{}] 완료: {}건", statType, valDate, entities.size());
        } catch (Exception e) {
            log.error("[G1BuildingSync] bems_stat_monthly [{}][{}] 실패: {}", statType, valDate, e.getMessage());
        }
    }

    // ── KREMS Plant ───────────────────────────────────────────
    @Transactional
    public void syncKremsPlant() {
        try {
            List<com.pyeongtaek.carbon.dto.krems.ResPlant> fetched =
                    fetchAllPages(p -> ptscClient.getPlants(p, PAGE_SIZE), 0);
            if (fetched.isEmpty()) {
                log.warn("[G1BuildingSync] krems_plant API 응답 0건 — 기존 데이터 유지");
                return;
            }
            List<KremsPlant> entities = fetched.stream()
                    .map(r -> KremsPlant.builder()
                            .plantSeq(r.getPlantSeq())
                            .plantNm(r.getPlantNm())
                            .addr(r.getAddr())
                            .addrDetail(r.getAddrDetail())
                            .latitude(toBigDecimal(r.getLatitude()))
                            .longitude(toBigDecimal(r.getLongitude()))
                            .email(r.getEmail())
                            .planNo(r.getPlanNo())
                            .energySrc(r.getEnergySrc())
                            .energyType(r.getEnergyType())
                            .syncedAt(LocalDateTime.now())
                            .build())
                    .toList();
            long pyeongtaek = countPyeongtaek(entities.stream().map(KremsPlant::getAddr).toList());
            if (pyeongtaek == 0 && kremsPlantRepo.count() > 0) {
                log.error("[G1BuildingSync] krems_plant 응답 {}건에 평택시 발전소가 없어 교체하지 않는다 — 기존 유지",
                        entities.size());
                return;
            }
            kremsPlantRepo.deleteAllInBatch();
            kremsPlantRepo.saveAll(entities);
            log.debug("[G1BuildingSync] krems_plant 동기화 완료: {}건 (평택 {}건)", entities.size(), pyeongtaek);
        } catch (Exception e) {
            log.error("[G1BuildingSync] krems_plant 실패: {}", e.getMessage());
        }
    }

    // ── KREMS Stat Hourly ─────────────────────────────────────
    // searchDate: yyyyMMddHH — API는 HH를 무시하고 해당 날짜의 모든 시간별 수신분을 반환한다.
    public void syncKremsStatHourly(String searchDate) {
        solarHourlyIngestion.sync(LocalDate.parse(searchDate.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE));
    }

    void refreshSolarExpectedPlants() { solarHourlyIngestion.refreshExpectedPlants(); }

    // ── KREMS Stat Daily ──────────────────────────────────────
    @Transactional
    public void syncKremsStatDaily(String searchDate) {
        try {
            LocalDate date = LocalDate.parse(searchDate, DateTimeFormatter.ofPattern("yyyyMMdd"));
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = start.plusDays(1);

            List<Map<String, Object>> fetched =
                    fetchAllPages(p -> ptscClient.getKremsStats(Period.DA.getCode(), "pv", searchDate, p, PAGE_SIZE), 0);
            if (fetched.isEmpty()) {
                log.warn("[G1BuildingSync] krems_stat_daily [{}] API 응답 0건 — 기존 데이터 유지", searchDate);
                return;
            }
            List<KremsStatDaily> entities = toKremsStatDailyList(fetched);
            kremsStatDailyRepo.deleteByDateRange(start, end);
            kremsStatDailyRepo.saveAll(entities);
            log.debug("[G1BuildingSync] krems_stat_daily [{}] 완료: {}건", searchDate, entities.size());
        } catch (Exception e) {
            log.error("[G1BuildingSync] krems_stat_daily 실패: {}", e.getMessage());
        }
    }

    // ── KREMS Stat Monthly ────────────────────────────────────
    @Transactional
    public void syncKremsStatMonthly(String searchDate) {
        try {
            LocalDate date = LocalDate.parse(searchDate + "01", DateTimeFormatter.ofPattern("yyyyMMdd"));
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = start.plusMonths(1);

            List<Map<String, Object>> fetched =
                    fetchAllPages(p -> ptscClient.getKremsStats(Period.MO.getCode(), "pv", searchDate, p, PAGE_SIZE), 0);
            if (fetched.isEmpty()) {
                log.warn("[G1BuildingSync] krems_stat_monthly [{}] API 응답 0건 — 기존 데이터 유지", searchDate);
                return;
            }
            List<KremsStatMonthly> entities = toKremsStatMonthlyList(fetched);
            kremsStatMonthlyRepo.deleteByDateRange(start, end);
            kremsStatMonthlyRepo.saveAll(entities);
            log.debug("[G1BuildingSync] krems_stat_monthly [{}] 완료: {}건", searchDate, entities.size());
        } catch (Exception e) {
            log.error("[G1BuildingSync] krems_stat_monthly 실패: {}", e.getMessage());
        }
    }

    // ── 변환 헬퍼 ──────────────────────────────────────────────

    private List<KremsStatHourly> toKremsStatHourlyList(List<Map<String, Object>> list) {
        List<KremsStatHourly> result = new ArrayList<>();
        for (Map<String, Object> m : list) {
            result.add(KremsStatHourly.builder()
                    .plantSeq(toInt(m.get("plant_seq")))
                    .modemSeq(toInt(m.get("modem_seq")))
                    .cidSeq(toInt(m.get("cid_seq")))
                    .sumDt(toDateTime(m.get("sum_dt")))
                    .phaseType(str(m.get("phase_type")))
                    .powGen(toBigDecimal(m.get("pow_gen")))
                    .powAccumGen(toBigDecimal(m.get("pow_accum_gen")))
                    .pvVolt(toBigDecimal(m.get("pv_volt")))
                    .pvAmpe(toBigDecimal(m.get("pv_ampe")))
                    .pvPow(toBigDecimal(m.get("pv_pow")))
                    .curPow(toBigDecimal(m.get("cur_pow")))
                    .factor(toBigDecimal(m.get("factor")))
                    .frequency(toBigDecimal(m.get("frequency")))
                    .outVolt(toBigDecimal(m.get("out_volt")))
                    .outAmpe(toBigDecimal(m.get("out_ampe")))
                    .lineVoltRs(toBigDecimal(m.get("line_volt_rs")))
                    .lineVoltSt(toBigDecimal(m.get("line_volt_st")))
                    .lineVoltTr(toBigDecimal(m.get("line_volt_tr")))
                    .lineAmpR(toBigDecimal(m.get("line_amp_r")))
                    .lineAmpS(toBigDecimal(m.get("line_amp_s")))
                    .lineAmpT(toBigDecimal(m.get("line_amp_t")))
                    .crDt(toDateTime(m.get("cr_dt")))
                    .syncedAt(LocalDateTime.now())
                    .build());
        }
        return result;
    }

    private List<KremsStatDaily> toKremsStatDailyList(List<Map<String, Object>> list) {
        List<KremsStatDaily> result = new ArrayList<>();
        for (Map<String, Object> m : list) {
            result.add(KremsStatDaily.builder()
                    .plantSeq(toInt(m.get("plant_seq")))
                    .modemSeq(toInt(m.get("modem_seq")))
                    .cidSeq(toInt(m.get("cid_seq")))
                    .sumDt(toDateTime(m.get("sum_dt")))
                    .phaseType(str(m.get("phase_type")))
                    .powGen(toBigDecimal(m.get("pow_gen")))
                    .powAccumGen(toBigDecimal(m.get("pow_accum_gen")))
                    .pvVolt(toBigDecimal(m.get("pv_volt")))
                    .pvAmpe(toBigDecimal(m.get("pv_ampe")))
                    .pvPow(toBigDecimal(m.get("pv_pow")))
                    .curPow(toBigDecimal(m.get("cur_pow")))
                    .factor(toBigDecimal(m.get("factor")))
                    .frequency(toBigDecimal(m.get("frequency")))
                    .outVolt(toBigDecimal(m.get("out_volt")))
                    .outAmpe(toBigDecimal(m.get("out_ampe")))
                    .lineVoltRs(toBigDecimal(m.get("line_volt_rs")))
                    .lineVoltSt(toBigDecimal(m.get("line_volt_st")))
                    .lineVoltTr(toBigDecimal(m.get("line_volt_tr")))
                    .lineAmpR(toBigDecimal(m.get("line_amp_r")))
                    .lineAmpS(toBigDecimal(m.get("line_amp_s")))
                    .lineAmpT(toBigDecimal(m.get("line_amp_t")))
                    .crDt(toDateTime(m.get("cr_dt")))
                    .syncedAt(LocalDateTime.now())
                    .build());
        }
        return result;
    }

    private List<KremsStatMonthly> toKremsStatMonthlyList(List<Map<String, Object>> list) {
        List<KremsStatMonthly> result = new ArrayList<>();
        for (Map<String, Object> m : list) {
            result.add(KremsStatMonthly.builder()
                    .plantSeq(toInt(m.get("plant_seq")))
                    .modemSeq(toInt(m.get("modem_seq")))
                    .cidSeq(toInt(m.get("cid_seq")))
                    .sumDt(toDateTime(m.get("sum_dt")))
                    .phaseType(str(m.get("phase_type")))
                    .powGen(toBigDecimal(m.get("pow_gen")))
                    .powAccumGen(toBigDecimal(m.get("pow_accum_gen")))
                    .pvVolt(toBigDecimal(m.get("pv_volt")))
                    .pvAmpe(toBigDecimal(m.get("pv_ampe")))
                    .pvPow(toBigDecimal(m.get("pv_pow")))
                    .curPow(toBigDecimal(m.get("cur_pow")))
                    .factor(toBigDecimal(m.get("factor")))
                    .frequency(toBigDecimal(m.get("frequency")))
                    .outVolt(toBigDecimal(m.get("out_volt")))
                    .outAmpe(toBigDecimal(m.get("out_ampe")))
                    .lineVoltRs(toBigDecimal(m.get("line_volt_rs")))
                    .lineVoltSt(toBigDecimal(m.get("line_volt_st")))
                    .lineVoltTr(toBigDecimal(m.get("line_volt_tr")))
                    .lineAmpR(toBigDecimal(m.get("line_amp_r")))
                    .lineAmpS(toBigDecimal(m.get("line_amp_s")))
                    .lineAmpT(toBigDecimal(m.get("line_amp_t")))
                    .crDt(toDateTime(m.get("cr_dt")))
                    .syncedAt(LocalDateTime.now())
                    .build());
        }
        return result;
    }

    private String str(Object o) {
        return o != null ? o.toString() : null;
    }

    private Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(o.toString()); } catch (Exception e) { return null; }
    }

    private BigDecimal toBigDecimal(Object o) {
        if (o == null) return null;
        if (o instanceof BigDecimal bd) return bd;
        if (o instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        try { return new BigDecimal(o.toString()); } catch (Exception e) { return null; }
    }

    private LocalDateTime toDateTime(Object o) {
        if (o == null) return null;
        try {
            return LocalDateTime.parse(o.toString(),
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) { return null; }
    }
}
