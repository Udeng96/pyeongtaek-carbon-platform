package com.pyeongtaek.sendreward.service;

import com.pyeongtaek.sendreward.config.CityCubeProperties;
import com.pyeongtaek.sendreward.dto.citycube.ResToken;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

/**
 * CityCube 액세스 토큰 발급·보관 (연동가이드 01장).
 *
 * <p>OAuth2.0 Password Credentials. 토큰은 만료 전까지 재사용한다.
 * 유효기간은 응답의 expires_in 을 그대로 쓴다 — 명세 예시는 약 12시간이지만
 * 실제 응답은 훨씬 길게 오고, 환경마다 다를 수 있다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CityCubeTokenService {

    /** 만료 직전에 잡히지 않도록 앞당겨 갱신하는 여유. */
    private static final long EXPIRY_MARGIN_SECONDS = 60;

    private final CityCubeProperties props;
    private final ClientHttpRequestFactory requestFactory;

    private RestClient authClient;

    private String cachedToken;
    private Instant expiresAt;

    @PostConstruct
    void init() {
        this.authClient = RestClient.builder()
                .baseUrl(props.getAuthUrl())
                .requestFactory(requestFactory)
                .build();
    }

    /** 캐시된 토큰을 준다. 없거나 만료가 임박했으면 새로 발급한다. */
    public synchronized String getToken() {
        if (cachedToken != null && expiresAt != null
                && Instant.now().isBefore(expiresAt.minusSeconds(EXPIRY_MARGIN_SECONDS))) {
            return cachedToken;
        }
        return issue();
    }

    /** 401 을 받았을 때 쓴다. 캐시를 버리고 새로 발급한다. */
    public synchronized String reissue() {
        log.info("[CityCube] 토큰 재발급 - 401 응답");
        cachedToken = null;
        return issue();
    }

    public synchronized void invalidate() { cachedToken = null; expiresAt = null; }

    private String issue() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", props.getClientId());
        form.add("scope", props.getScope());
        form.add("username", props.getUsername());
        form.add("password", props.getPassword());

        ResToken res = authClient.post()
                .uri("/oauth/token")
                .header(HttpHeaders.AUTHORIZATION, basicHeader())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(ResToken.class);

        if (res == null || !org.springframework.util.StringUtils.hasText(res.getAccessToken())
                || res.getExpiresIn() <= EXPIRY_MARGIN_SECONDS) {
            throw new IllegalStateException("토큰 응답의 access_token 또는 expires_in이 유효하지 않습니다");
        }

        Instant newExpiresAt = Instant.now().plusSeconds(res.getExpiresIn());
        cachedToken = res.getAccessToken();
        expiresAt = newExpiresAt;
        log.info("[CityCube] 토큰 발급 - scope={}, 만료={}", res.getScope(), expiresAt);
        return cachedToken;
    }

    private String basicHeader() {
        String raw = props.getClientId() + ":" + props.getClientSecret();
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
