package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.entity.petlang.PetlangRobot;
import com.pyeongtaek.carbon.repository.petlang.PetlangRobotRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 수거 장비의 현재 상태를 화면 조회 시점에 수집한다.
 * 위치 이력은 쌓지 않고 장비별 마지막 상태를 보관한다.
 * 공유 캐시는 중복 호출을 방지하고 실패 시 직전 상태를 유지한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PetlangRobotService {

    /** 공유 캐시의 갱신 간격. */
    private static final Duration TTL = Duration.ofSeconds(15);

    /**
     * 이 시간 안에 한 번이라도 받았으면 수신으로 본다.
     *
     * <p>일시적인 호출 실패와 지속적인 미수신을 구분하기 위해 유예 시간을 둔다.
     */
    private static final Duration RECEIVE_GRACE = Duration.ofMinutes(5);

    /** 알 수 없는 상태 코드가 와도 화면이 깨지지 않도록 UNKNOWN 으로 떨어뜨린다. */
    private static final Set<String> KNOWN_STATUS =
            Set.of("MOVING", "STOPPED", "STANDBY", "CHARGING", "OFFLINE", "UNKNOWN");

    @Value("${app.preview.read-only:true}")
    private boolean readOnlyPreview;

    @Value("${petlang.base-url}")
    private String baseUrl;

    @Value("${petlang.api-key}")
    private String apiKey;
    private final RestClient.Builder restClientBuilder;
    private final PetlangRobotRepository robotRepo;

    private RestClient restClient;

    private final ReentrantLock refreshLock = new ReentrantLock();
    private volatile List<PetlangRobot> cached = List.of();
    /** 성공·실패를 가리지 않은 마지막 호출 시각. 실패해도 바로 다시 부르지 않기 위해 둔다. */
    private volatile Instant lastTryAt = Instant.EPOCH;
    /** 마지막으로 성공한 호출 시각. 이 값이 오래되면 미수신이다. */
    private volatile Instant lastOkAt = Instant.EPOCH;
    /** 이번 응답에 위치가 없어서 저장된 위치로 채운 로봇. 지금 위치가 아니다. */
    private volatile Set<String> filledCoordCodes = Set.of();

    @PostConstruct
    public void init() {
        if (readOnlyPreview) return;
        // 화면이 기다리는 호출이라 수집 쪽(30초)보다 짧게 끊는다.
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);
        factory.setReadTimeout(5_000);
        this.restClient = restClientBuilder
                .requestFactory(factory)
                .baseUrl(baseUrl)
                .defaultHeader("REVIEW_ONLY_HEADER", apiKey)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * 대장에 있는 로봇을 모두 내려준다. 방금 받은 로봇은 받은 값으로, 이번 응답에 없던
     * 로봇은 대장에 저장된 마지막 값으로 채우고 live=false 를 붙인다. 그래야 페트랑
     * 목록에서 빠진 로봇도 마커가 남는다.
     */
    public List<Map<String, Object>> getRobots() {
        List<PetlangRobot> live = fetchCached();

        // 마지막 성공이 5분 안쪽이면 수신으로 본다. 한 번 실패로 뒤집지 않는다.
        boolean ok = Duration.between(lastOkAt, Instant.now()).compareTo(RECEIVE_GRACE) < 0;
        Set<String> filled = filledCoordCodes;
        Set<String> liveCodes = new LinkedHashSet<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PetlangRobot r : live) {
            liveCodes.add(r.getRobotCode());
            // 미수신이거나, 수신이어도 이번 응답에 위치가 없었으면 지금 위치가 아니다.
            rows.add(toRow(r, ok, !ok || filled.contains(r.getRobotCode())));
        }
        for (PetlangRobot r : robotRepo.findAll()) {
            if (!liveCodes.contains(r.getRobotCode())) rows.add(toRow(r, false, true));
        }
        // 화면 목록이 로봇 순서에 기대고 있다. 응답에 든 로봇이 바뀌어도 순서가
        // 흔들리지 않게 코드순으로 고정한다.
        rows.sort(Comparator.comparing(row -> String.valueOf(row.get("id"))));
        return rows;
    }

    /**
     * 캐시가 살아 있으면 그대로, 아니면 한 번만 갱신한다.
     * 다른 요청이 이미 갱신 중이면 기다리지 않고 지금 캐시를 준다.
     * 페트랑이 응답하지 않아도 화면이 비지 않게 직전 값을 그대로 쓴다.
     */
    private List<PetlangRobot> fetchCached() {
        if (restClient == null) return List.of();
        // 성공 여부와 관계없이 공유 캐시 갱신 간격을 유지한다.
        if (Duration.between(lastTryAt, Instant.now()).compareTo(TTL) < 0) return cached;

        if (!refreshLock.tryLock()) return cached;
        try {
            if (Duration.between(lastTryAt, Instant.now()).compareTo(TTL) < 0) return cached;
            refresh();
        } finally {
            refreshLock.unlock();
        }
        return cached;
    }

    private void refresh() {
        lastTryAt = Instant.now();
        try {
            Map<String, Object> body = restClient.get()
                    .uri("/REVIEW_ONLY_ENDPOINT")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            List<PetlangRobot> robots = parse(body);
            if (robots == null) {
                log.warn("[Robot] 로봇 상태 조회 : 응답 형식을 읽지 못함 · 직전 값 유지 ({}대)", cached.size());
                return;
            }
            // 위치나 배터리를 못 받았다고 저장해 둔 마지막 값을 지우면 안 된다.
            // 값이 없어진 게 아니라 이번에 못 받은 것뿐이다.
            Set<String> filled = keepLastKnown(robots);

            cached = robots;
            filledCoordCodes = filled;
            lastOkAt = Instant.now();
            // 대장은 덮어쓰기만 한다. 응답에서 빠진 로봇의 행은 지우지 않는다.
            if (!robots.isEmpty()) robotRepo.saveAll(robots);
            log.debug("[Robot] 로봇 상태 조회 : {}대", robots.size());
        } catch (Exception e) {
            // 캐시는 그대로 두어 직전 값이 계속 나가게 한다.
            // 수신·미수신은 마지막 성공 시각으로 따로 판정한다 (RECEIVE_GRACE).
            log.warn("[Robot] 로봇 상태 조회 실패 : {} · 직전 값 유지 ({}대)", e.getClass().getSimpleName(), cached.size());
        }
    }

    /**
     * 위치·배터리를 받지 못한 로봇은 대장에 저장된 마지막 값으로 채운다.
     * 위치를 채운 로봇 코드를 돌려준다 — 그 위치는 지금 위치가 아니다.
     */
    private Set<String> keepLastKnown(List<PetlangRobot> robots) {
        Map<String, PetlangRobot> stored = new HashMap<>();
        for (PetlangRobot r : robotRepo.findAll()) stored.put(r.getRobotCode(), r);

        Set<String> filled = new HashSet<>();
        for (PetlangRobot r : robots) {
            PetlangRobot old = stored.get(r.getRobotCode());
            if (old == null) continue;
            if ((r.getLatitude() == null || r.getLongitude() == null)
                    && old.getLatitude() != null && old.getLongitude() != null) {
                r.setLatitude(old.getLatitude());
                r.setLongitude(old.getLongitude());
                filled.add(r.getRobotCode());
            }
            if (r.getBattery() == null) r.setBattery(old.getBattery());
        }
        return filled;
    }

    /**
     * 응답의 data 배열을 확인한다.
     * 빈 배열은 정상이므로 그대로 빈 목록이 된다.
     */
    @SuppressWarnings("unchecked")
    private List<PetlangRobot> parse(Map<String, Object> body) {
        if (body == null) return null;
        if (!(body.get("data") instanceof List<?> data)) return null;
        LocalDateTime now = LocalDateTime.now();
        return data.stream()
                .filter(Map.class::isInstance)
                .map(o -> toEntity((Map<String, Object>) o, now))
                .filter(r -> r.getRobotCode() != null)
                .toList();
    }

    private PetlangRobot toEntity(Map<String, Object> r, LocalDateTime now) {
        String status = r.get("robotStatus") instanceof String s && KNOWN_STATUS.contains(s) ? s : "UNKNOWN";

        return PetlangRobot.builder()
                .robotCode(r.get("robotId") instanceof String s ? s : null)
                .latitude(r.get("latitude") instanceof Number n ? n.doubleValue() : null)
                .longitude(r.get("longitude") instanceof Number n ? n.doubleValue() : null)
                .robotStatus(status)
                .battery(r.get("battery") instanceof Number n ? n.intValue() : null)
                .charging(r.get("charging") instanceof Boolean b ? b : null)
                .docked(r.get("docked") instanceof Boolean b ? b : null)
                .reportedAt(parseReportedAt(r.get("updatedAt")))
                .syncedAt(now)
                .build();
    }

    /** 응답의 updatedAt 은 오프셋 없는 로컬 시각 형식이다 (KST). */
    private LocalDateTime parseReportedAt(Object raw) {
        if (!(raw instanceof String s) || s.isBlank()) return null;
        try {
            return LocalDateTime.parse(s);
        } catch (Exception e) {
            log.warn("[Robot] updatedAt 형식을 읽지 못함");
            return null;
        }
    }

    /** 마커 목록(pet-collectors 등)과 같은 모양으로 맞춘다. */
    private Map<String, Object> toRow(PetlangRobot r, boolean live, boolean lastKnownPosition) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", r.getRobotCode());
        row.put("name", r.getRobotCode());   // 페트랑이 이름을 주지 않는다
        row.put("lat", r.getLatitude());     // null 가능 — 위치를 받지 못한 로봇
        row.put("lon", r.getLongitude());
        row.put("status", r.getRobotStatus());
        row.put("battery", r.getBattery());
        row.put("charging", r.getCharging());
        row.put("docked", r.getDocked());
        row.put("updatedAt", r.getReportedAt());
        row.put("live", live);               // false = 이번 응답에 없던 로봇, 저장된 마지막 값
        // true = 위치가 지금 값이 아니라 마지막으로 받은 값
        row.put("lastKnownPosition", r.getLatitude() != null && lastKnownPosition);
        return row;
    }
}
