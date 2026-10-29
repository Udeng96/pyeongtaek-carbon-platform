package com.pyeongtaek.reward.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** JSON 파싱 실패 요청도 수신 이력에 남길 수 있도록 읽힌 본문을 보관한다. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@lombok.extern.slf4j.Slf4j
public class RewardRequestCacheFilter extends OncePerRequestFilter {
    private static final ObjectMapper JSON = new ObjectMapper();
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"/api/G6/rewardData".equals(request.getRequestURI());
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var cachedRequest = new ContentCachingRequestWrapper(request, 65_536);
        var cachedResponse = new ContentCachingResponseWrapper(response);
        long started = System.nanoTime();
        try {
            chain.doFilter(cachedRequest, cachedResponse);
            // Security에서 반려한 응답도 포함한다. 이 필터는 rewardData에만 적용하므로
            // 로그인 응답의 access_token은 기록하지 않는다. 클라이언트 수신 확인 로그는 아니다.
            String rewId = "null", lnkTgt = "null";
            try {
                var body = JSON.readTree(cachedRequest.getContentAsByteArray());
                if (body != null) {
                    rewId = body.path("rewId").toString();
                    lnkTgt = body.path("lnkTgt").toString();
                }
            } catch (IOException ignored) { /* JSON 오류도 응답 본문은 기록한다. */ }
            String body = new String(cachedResponse.getContentAsByteArray(), StandardCharsets.UTF_8)
                    .replace("\r", "\\r").replace("\n", "\\n");
            log.info("[RewardResponse] 응답 반환 - rewId={}, lnkTgt={}, httpStatus={}, elapsedMs={}, body={}",
                    rewId, lnkTgt, cachedResponse.getStatus(), (System.nanoTime() - started) / 1_000_000, body);
        } finally {
            // 캐시한 실제 응답을 반드시 복사해야 호출자가 빈 응답을 받지 않는다.
            cachedResponse.copyBodyToResponse();
        }
    }
}
