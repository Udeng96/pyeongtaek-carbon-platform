package com.pyeongtaek.carbon.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.carbon.entity.g3.G3Device;
import com.pyeongtaek.carbon.repository.g3.G3DeviceRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * G3 IoT 장비 동기화 — 장비 목록과 측정값(rawdata)을 받아 저장한다.
 *
 * <p>연동 대상은 그린 포레스트(green-back)와 같은 IoT 플랫폼이다 (2026-09-28 변경).
 * 기존 주소(192.0.2.175:38081)는 응답이 없어 2026-08-13 이후 수집이 멈춰 있었다.
 * 운영 서버에서 검증한 공개 /forest/iot 도메인을 설정으로 사용한다.
 *
 * <pre>
 *   장비 목록 : GET {base}/api/v1.0/device?clientCd=&siteCd=
 *   측정값    : GET {base}/api/v1.0/device/{dvcPkId}/rawdata?startDtm=&endDtm=  (yyyyMMddHHmmssSSS)
 *   인증      : 헤더 API-KEY
 * </pre>
 *
 * 측정값은 스트림마다 {@code [타임스탬프(ms), 값]} 목록으로 오며 값 구조는 모델마다 다르다.
 * JSON 문자열은 JSON 객체로 정규화하고, 원천 시각을 보존한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class G3SyncService {
    @org.springframework.beans.factory.annotation.Value("${app.preview.read-only:false}")
    private boolean readOnlyPreview;


    @Value("${g3.base-url}")
    private String baseUrl;
    @Value("${g3.api-key}")
    private String apiKey;
    @Value("${g3.client-cd}")
    private String clientCd;
    @Value("${g3.site-cd}")
    private String siteCd;
    @Value("${g3.raw-window-hours}")
    private int rawWindowHours;
    @Value("${g3.initial-history-days:30}")
    private int initialHistoryDays = 30;
    @Value("${g3.allowed-models:CARBON_DEVICE_01}")
    private String allowedModels = "CARBON_DEVICE_01";

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    /** 목록 API 기본 페이지 크기가 10 이라 명시한다. 평택 장비가 늘어도 잘리지 않게 넉넉히 준다. */
    private static final int PAGE_ROWS = 500;
    private static final DateTimeFormatter RAW_DTM = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final G3DeviceRepository deviceRepo;
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;
    private final RestClient.Builder restClientBuilder;
    private final ApiCallAuditService audit;

    private RestClient restClient;

    @PostConstruct
    public void init() {
        if (readOnlyPreview) return;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(30_000);
        this.restClient = restClientBuilder
                .requestFactory(factory)
                .baseUrl(baseUrl)
                .defaultHeader("API-KEY", apiKey)
                .defaultHeader("accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /** 매시 정각 장비 목록과 최근 측정값을 갱신한다. 시작 직후에는 수집하지 않는다. */
    @Scheduled(cron = "${g3.sync-cron:0 0 * * * *}", zone = "Asia/Seoul")
    public synchronized void sync() {
        if (readOnlyPreview) return;
        var devices = syncDevices();
        if (devices.isEmpty()) return;
        int rows = 0;
        for (var device : devices) {
            Boolean hasHistory=jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM g3.g3_device_data WHERE dvc_pk_id=:id)",Map.of("id",device.getDvcPkId()),Boolean.class);
            if (!Boolean.TRUE.equals(hasHistory)) {
                var today=java.time.LocalDate.now(KST);
                for (int day=Math.max(1,Math.min(initialHistoryDays,90))-1;day>=0;day--) {
                    var date=today.minusDays(day);
                    rows+=syncRawData(device,date.atStartOfDay().format(RAW_DTM),
                        (day==0?LocalDateTime.now(KST):date.plusDays(1).atStartOfDay().minusNanos(1_000_000)).format(RAW_DTM));
                }
            } else rows += syncRawData(device);
        }
        log.info("[G3Sync] 장비 {}대, 측정값 {}건 저장", devices.size(), rows);
    }

    /**
     * 장비 목록. 응답에 없는 장비도 지우지 않고 남긴다 — 환경마다 등록된 장비가 달라
     * (운영 CARBON_DEVICE_01 / 개발 CARBON_CAPTURE_01) 지우면 화면에서 기존 장비가 사라진다.
     * 반환값은 이번 응답에 온 장비만이다. 측정값은 이 목록에 대해서만 요청한다.
     */
    @Transactional
    public List<G3Device> syncDevices() {
        if (readOnlyPreview) return List.of();
        try {
            Map<String, Object> response = audit.fetch(new ApiCallAuditService.Call(
                    "G3_DEVICES", "g3.g3_device", baseUrl + "/api/v1.0/device",
                    Map.of("clientCd", clientCd, "siteCd", siteCd, "page", 1, "rows", PAGE_ROWS), 1),
                    () -> restClient.get()
                            .uri("/api/v1.0/device?clientCd={c}&siteCd={s}&page=1&rows={r}", clientCd, siteCd, PAGE_ROWS)
                            .retrieve().toEntity(new ParameterizedTypeReference<Map<String, Object>>() {}),
                    this::validateDevices);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> dataList = response == null ? null
                    : (List<Map<String, Object>>) response.get("data");
            if (dataList == null || dataList.isEmpty()) {
                log.warn("[G3Sync] 장비 목록 0건 — 기존 데이터 유지");
                return List.of();
            }

            LocalDateTime now = LocalDateTime.now(KST);
            List<G3Device> entities = dataList.stream()
                    .filter(m -> java.util.Arrays.stream(allowedModels.split(",")).map(String::trim).anyMatch(model->model.equals(str(m,"modelId"))))
                    .map(m -> G3Device.builder()
                            .dvcPkId(str(m, "dvcPkId"))
                            .dvcNm(str(m, "dvcNm"))
                            .modelId(str(m, "modelId"))
                            .dvcSt(str(m, "dvcSt"))
                            .dvcUseYn(str(m, "dvcUseYn"))
                            .lastActiveTime(str(m, "lastActiveTime"))
                            .coordx(toDouble(m, "coordx"))
                            .coordy(toDouble(m, "coordy"))
                            .syncedAt(now)
                            .build())
                    .toList();

            deviceRepo.saveAll(entities);
            return entities;
        } catch (Exception e) {
            log.error("[G3Sync] 장비 목록 동기화 실패: {}", e.getMessage());
            return List.of();
        }
    }

    /** 최근 구간의 측정값. 같은 (장비, 스트림, 시각) 은 덮어쓴다. */
    int syncRawData(G3Device device) {
        if (readOnlyPreview) return 0;
        LocalDateTime now = LocalDateTime.now(KST);
        String start = now.minusHours(rawWindowHours).format(RAW_DTM);
        String end = now.format(RAW_DTM);
        return syncRawData(device,start,end);
    }

    int syncRawData(G3Device device,String start,String end) {
        if (readOnlyPreview) return 0;
        LocalDateTime now=LocalDateTime.now(KST);
        try {
            String path = "/api/v1.0/device/" + device.getDvcPkId() + "/rawdata";
            Map<String, Object> response = audit.fetch(new ApiCallAuditService.Call(
                    "G3_RAW_HO", "g3.g3_device_data", baseUrl + path,
                    Map.of("deviceId", device.getDvcPkId(), "startDtm", start, "endDtm", end), 1),
                    () -> restClient.get()
                            .uri("/api/v1.0/device/{id}/rawdata?startDtm={s}&endDtm={e}", device.getDvcPkId(), start, end)
                            .retrieve().toEntity(new ParameterizedTypeReference<Map<String, Object>>() {}),
                    this::validateRawData);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> streams = response == null ? null
                    : (List<Map<String, Object>>) response.get("data");
            if (streams == null) return 0;

            int saved = 0;
            for (var stream : streams) {
                String streamNm = str(stream, "streamNm");
                @SuppressWarnings("unchecked")
                List<List<Object>> points = (List<List<Object>>) stream.get("data");
                if (streamNm == null || points == null) continue;
                for (var point : points) {
                    if (point.size() < 2 || point.get(0) == null || point.get(1) == null) continue;
                    long epochMs = epoch(point.get(0));
                    saved += save(device.getDvcPkId(), streamNm,
                            LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), KST), point.get(1), now);
                }
            }
            return saved;
        } catch (Exception e) {
            log.error("[G3Sync] 측정값 동기화 실패 [{}]: {}", device.getDvcNm(), e.getMessage());
            return 0;
        }
    }

    private int save(String deviceId, String streamNm, LocalDateTime measuredAt, Object payload, LocalDateTime now) {
        String body;
        try { body = normalizePayload(payload); }
        catch (Exception e) { log.warn("[G3Sync] payload 직렬화 실패 [{}]: {}", deviceId, e.getMessage()); return 0; }
        return jdbc.update("""
                INSERT INTO g3.g3_device_data (dvc_pk_id, stream_nm, measured_at, payload, synced_at)
                VALUES (:id, :stream, :at, CAST(:payload AS jsonb), :synced)
                ON CONFLICT (dvc_pk_id, stream_nm, measured_at)
                DO UPDATE SET payload = EXCLUDED.payload, synced_at = EXCLUDED.synced_at
                WHERE g3.g3_device_data.payload IS DISTINCT FROM EXCLUDED.payload
                """, new MapSqlParameterSource().addValue("id", deviceId).addValue("stream", streamNm)
                .addValue("at", measuredAt).addValue("payload", body).addValue("synced", now));
    }

    private List<?> responseData(Map<String, Object> body) {
        if (body == null) throw new IllegalStateException("Missing IoT response");
        String code = String.valueOf(body.get("responseCode"));
        if (!"2000".equals(code)) throw new ApiCallAuditService.ProviderResultException(code);
        if (!(body.get("data") instanceof List<?> data)) throw new IllegalStateException("Missing IoT data array");
        return data;
    }

    private int validateDevices(Map<String, Object> body) {
        var data = responseData(body);
        var ids = new java.util.HashSet<String>();
        for (Object item : data) {
            if (!(item instanceof Map<?, ?> row) || !(row.get("dvcPkId") instanceof String id)
                    || id.isBlank() || !ids.add(id)) throw new IllegalStateException("Invalid IoT device");
        }
        if (body.get("pageInfo") instanceof Map<?, ?> page && page.get("totalPage") != null
                && Integer.parseInt(page.get("totalPage").toString()) > 1)
            throw new IllegalStateException("IoT devices exceed supported single page; refusing partial import");
        return data.size();
    }

    private int validateRawData(Map<String, Object> body) {
        int count = 0;
        for (Object item : responseData(body)) {
            if (!(item instanceof Map<?, ?> stream)) throw new IllegalStateException("Invalid IoT stream");
            // The provider returns [{},{},{}] for a successful query without measurements.
            if (stream.isEmpty()) continue;
            if (!(stream.get("streamNm") instanceof String name) || name.isBlank()
                    || !(stream.get("data") instanceof List<?> points)) throw new IllegalStateException("Invalid IoT stream data");
            for (Object value : points) {
                if (!(value instanceof List<?> point) || point.size() < 2 || point.get(1) == null)
                    throw new IllegalStateException("Invalid IoT measurement");
                LocalDateTime.ofInstant(Instant.ofEpochMilli(epoch(point.get(0))), KST);
                normalizePayload(point.get(1));
                count++;
            }
        }
        return count;
    }

    private long epoch(Object value) {
        if (!(value instanceof Number)) throw new IllegalStateException("Invalid IoT timestamp");
        return new java.math.BigDecimal(value.toString()).longValueExact();
    }

    private String normalizePayload(Object value) {
        try {
            var node = value instanceof String text ? json.readTree(text) : json.valueToTree(value);
            if (node == null || node.isNull()) throw new IllegalArgumentException("Empty IoT payload");
            return json.writeValueAsString(node);
        } catch (Exception e) { throw new IllegalArgumentException("Invalid IoT JSON payload", e); }
    }

    private String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v != null ? v.toString() : null;
    }

    private Double toDouble(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) return null;
        try { return Double.parseDouble(v.toString()); } catch (Exception e) { return null; }
    }
}
