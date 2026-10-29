package com.pyeongtaek.carbon.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 홈 '데이터 건강도' 카드 — {@link DeviceHealthService} 의 장비 목록을 정상/오류/미수신으로 요약한다.
 * 데이터 모니터링 화면과 같은 판정을 쓰므로 두 화면의 숫자가 항상 같다.
 */
@Service
@RequiredArgsConstructor
public class DataHealthService {

    private final DeviceHealthService deviceHealth;

    public Map<String, Object> getStats() { return getStats(null); }

    public Map<String, Object> getStats(Integer requestedYear) {
        var today = HomeYear.today();
        int year = HomeYear.resolve(requestedYear, today);
        // 장비별 과거 상태를 남기는 테이블이 없어 지난 연도는 재구성할 수 없다.
        if (year != today.getYear()) {
            Map<String, Object> unavailable = new LinkedHashMap<>();
            unavailable.put("year", year);
            unavailable.put("status", "NO_HISTORY");
            for (String key : new String[]{"total", "normal", "normalBadge", "error", "inactive"})
                unavailable.put(key, null);
            return unavailable;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("year", year);
        result.put("status", "CURRENT_SNAPSHOT");
        result.putAll(deviceHealth.summary(deviceHealth.devices()));
        return result;
    }
}
