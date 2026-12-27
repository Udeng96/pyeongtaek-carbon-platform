package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.entity.petlang.PetlangMachine;
import com.pyeongtaek.carbon.entity.petlang.PetlangMachineStatus;
import com.pyeongtaek.carbon.repository.petlang.PetlangMachineRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangMachineStatusRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PetlangSyncService {
    @org.springframework.beans.factory.annotation.Value("${app.preview.read-only:false}")
    private boolean readOnlyPreview;


    @Value("${petlang.base-url}")
    private String baseUrl;

    @Value("${petlang.api-key}")
    private String apiKey;

    private final PetlangMachineRepository machineRepo;
    private final PetlangMachineStatusRepository statusRepo;
    private final RestClient.Builder restClientBuilder;
    private final ApiCallAuditService audit;

    private RestClient restClient;

    @PostConstruct
    public void init() {
        if (readOnlyPreview) return;
        // 타임아웃이 없으면 응답이 오지 않을 때 소켓 읽기에서 무한 대기한다.
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(30_000);
        this.restClient = restClientBuilder
                .requestFactory(factory)
                .baseUrl(baseUrl)
                .defaultHeader("X-Partner-Key", apiKey)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();

        // 앱 기동 시 수거기 목록 1회 동기화
        log.info("[PetlangSync] 앱 기동 — 수거기 목록 동기화 시작");
        syncMachines();
        log.info("[PetlangSync] 앱 기동 — 수거기 목록 동기화 완료");
    }

    // ── 5분마다 수거기 상태 동기화 ──────────────────────────────────────────
    @Scheduled(cron = "0 */5 * * * *")
    public void scheduledStatusSync() {
        log.debug("[PetlangSync] 수거기 상태 동기화 시작");
        syncMachineStatus();
        log.debug("[PetlangSync] 수거기 상태 동기화 완료");
    }

    /** 수거기 목록 동기화 (수동 트리거 가능) */
    @Transactional
    public void syncMachines() {
        try {
            Map<String, Object> body = fetch("/api/partner/v1/machines?size=200");
            List<Map<String, Object>> content = getContent(body);
            if (content == null) return;

            LocalDateTime now = LocalDateTime.now();
            List<PetlangMachine> entities = content.stream().map(m -> PetlangMachine.builder()
                    .machineCode(str(m, "machineCode"))
                    .name(str(m, "name"))
                    .location(str(m, "location"))
                    .latitude(toDouble(m, "latitude"))
                    .longitude(toDouble(m, "longitude"))
                    .installationDate(toLocalDate(str(m, "installationDate")))
                    .removalDate(toLocalDate(str(m, "removalDate")))
                    .updatedAt(toLocalDateTime(str(m, "updatedAt")))
                    .syncedAt(now)
                    .build()
            ).toList();

            statusRepo.deleteAllInBatch();
            machineRepo.deleteAllInBatch();
            machineRepo.saveAll(entities);
            log.info("[PetlangSync] 수거기 목록 {}건 저장", entities.size());
        } catch (Exception e) {
            log.error("[PetlangSync] 수거기 목록 동기화 실패: {}", e.getMessage(), e);
            return;
        }
        // 위에서 상태를 함께 지웠으므로 곧바로 다시 채운다.
        // 그러지 않으면 다음 5분 스케줄까지 데이터 건강도가 비어 보인다.
        syncMachineStatus();
    }

    /** 수거기 상태 동기화 (5분마다 + 수동 트리거 가능) */
    @Transactional
    public void syncMachineStatus() {
        try {
            Map<String, Object> body = fetch("/api/partner/v1/machine-status?size=200");
            List<Map<String, Object>> content = getContent(body);
            if (content == null) return;

            LocalDateTime now = LocalDateTime.now();
            List<PetlangMachineStatus> entities = content.stream().map(m -> PetlangMachineStatus.builder()
                    .machineCode(str(m, "machineCode"))
                    .isOperational(toBool(m, "isOperational"))
                    .isFull(toBool(m, "isFull"))
                    .isError(toBool(m, "isError"))
                    .currentLoadRate(toInt(m, "currentLoadRate"))
                    .lastStatusAt(toLocalDateTime(str(m, "lastStatusAt")))
                    .updatedAt(toLocalDateTime(str(m, "updatedAt")))
                    .syncedAt(now)
                    .build()
            ).toList();

            statusRepo.deleteAllInBatch();
            statusRepo.saveAll(entities);
            log.info("[PetlangSync] 수거기 상태 {}건 저장", entities.size());
        } catch (Exception e) {
            log.error("[PetlangSync] 수거기 상태 동기화 실패: {}", e.getMessage(), e);
        }
    }

    // ── 내부 헬퍼 ────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetch(String path) {
        if (path.startsWith("/api/partner/v1/machine-status?")) {
            return audit.fetch(new ApiCallAuditService.Call("PET_STATUS", "g4.petlang_machine_status",
                    baseUrl + "/api/partner/v1/machine-status", Map.of("size", 200), 1),
                    () -> restClient.get().uri(path).retrieve()
                            .toEntity(new ParameterizedTypeReference<Map<String, Object>>() {}),
                    body -> {
                        var content = getContent(body);
                        if (content == null) throw new IllegalStateException("Missing machine-status content");
                        return content.size();
                    });
        }
        return restClient.get()
                .uri(path)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> getContent(Map<String, Object> body) {
        if (body == null) return null;
        Object data = body.get("data");
        if (!(data instanceof Map<?, ?> dataMap)) return null;
        Object content = dataMap.get("content");
        if (!(content instanceof List<?>)) return null;
        return (List<Map<String, Object>>) content;
    }

    private String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v != null ? v.toString() : null;
    }

    private Double toDouble(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) return null;
        return ((Number) v).doubleValue();
    }

    private Integer toInt(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) return null;
        return ((Number) v).intValue();
    }

    private Boolean toBool(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) return false;
        return (Boolean) v;
    }

    private LocalDate toLocalDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.substring(0, 10)); } catch (Exception e) { return null; }
    }

    private LocalDateTime toLocalDateTime(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDateTime.parse(s.substring(0, 19), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (Exception e) { return null; }
    }
}
