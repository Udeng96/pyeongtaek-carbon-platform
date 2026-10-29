package com.pyeongtaek.carbon.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TokenCache {

    private final JwtTokenProvider jwtTokenProvider;
    private final String autoUserId;

    private volatile String token;

    public TokenCache(JwtTokenProvider jwtTokenProvider,
                      @Value("${app.log.user-id}") String autoUserId) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.autoUserId = autoUserId;
    }

    public synchronized String getOrRefresh() {
        if (token == null || !jwtTokenProvider.validateToken(token)) {
            token = jwtTokenProvider.createAccessToken(autoUserId);
            log.info("[TokenCache] 토큰 자동 갱신 (user: {})", autoUserId);
        }
        return token;
    }

    public synchronized void invalidate() {
        token = null;
    }
}
