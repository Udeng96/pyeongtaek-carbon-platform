package com.pyeongtaek.reward.utils;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

public final class RequestUtils {

    private static final int CLIENT_IP_MAX = 45;

    private RequestUtils() {
    }

    public static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        // 전달 헤더가 비었거나 컬럼 폭을 넘으면 연결 주소를 쓴다. 이력 저장 실패를 막는다.
        String first = forwarded == null ? null : forwarded.split(",", -1)[0].trim();
        if (StringUtils.hasText(first) && first.length() <= CLIENT_IP_MAX) return first;
        String remote = request.getRemoteAddr();
        return remote != null && remote.length() <= CLIENT_IP_MAX ? remote : null;
    }
}
