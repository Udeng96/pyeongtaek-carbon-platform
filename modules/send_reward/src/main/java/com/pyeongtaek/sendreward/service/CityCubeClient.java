package com.pyeongtaek.sendreward.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.sendreward.config.CityCubeProperties;
import com.pyeongtaek.sendreward.dto.citycube.ReqPointEarn;
import com.pyeongtaek.sendreward.dto.citycube.ResApiError;
import com.pyeongtaek.sendreward.dto.citycube.ResPointEarn;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;

/**
 * CityCube 업무 API 호출 (연동가이드 03.1 포인트 적립).
 *
 * <p>상태 코드로 분기해야 하므로 예외를 던지지 않는 exchange 로 원시 응답을 받는다.
 * 성패 판정은 하지 않고 응답 그대로 돌려준다 — 판정은 호출부의 책임이다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CityCubeClient {

    private static final String EARN_PATH = "/user/open/v1/point/earn";

    private final CityCubeProperties props;
    private final CityCubeTokenService tokenService;
    private final ClientHttpRequestFactory requestFactory;
    private final ObjectMapper objectMapper;

    private RestClient apiClient;

    @PostConstruct
    void init() {
        this.apiClient = RestClient.builder()
                .baseUrl(props.getApiUrl())
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * 포인트를 한 번 요청한다. 재시도는 송신 서비스에서 이력과 함께 관리한다.
     * 응답을 받지 못하면(타임아웃·네트워크 오류) httpStatus 가 null 인 결과를 준다.
     */
    public EarnResult earn(ReqPointEarn req) {
        String token;
        try {
            token = tokenService.getToken();
        } catch (Exception e) {
            return tokenFailure(e);
        }
        try {
            EarnResult result = call(req, token);
            if (Integer.valueOf(401).equals(result.httpStatus())) tokenService.invalidate();
            return result;
        } catch (Exception e) {
            log.warn("[CityCube] 적립 호출 실패 - extRefKey={}, 유형={}", req.getExtRefKey(), e.getClass().getSimpleName());
            return transportFailure(e, false);
        }
    }

    private EarnResult tokenFailure(Exception e) {
        Integer status = e instanceof org.springframework.web.client.RestClientResponseException http
                ? http.getStatusCode().value() : null;
        // 인증 응답 원문이나 토큰은 이력에 넣지 않는다. 적립 API 오류와 구분한다.
        String reason = "토큰 발급 실패: " + e.getClass().getSimpleName();
        log.warn("[CityCube] {} - status={}", reason, status);
        if (status == null) return transportFailure(e, true);
        return new EarnResult(status, "TOKEN_ISSUE_FAILED", null, null, reason);
    }

    private EarnResult transportFailure(Exception error, boolean token) {
        boolean timeout = false, network = false;
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            timeout |= cause instanceof java.net.SocketTimeoutException || cause instanceof java.net.http.HttpTimeoutException;
            network |= cause instanceof java.io.IOException;
        }
        String code = timeout ? (token ? "TOKEN_TIMEOUT" : "TIMEOUT")
                : network ? (token ? "TOKEN_NETWORK" : "NETWORK_ERROR") : "CLIENT_ERROR";
        String reason = (token ? "토큰 발급: " : "적립 요청: ")
                + (timeout ? "응답 시간 초과" : network ? "네트워크 오류로 응답 없음" : "내부 호출 오류")
                + " (" + error.getClass().getSimpleName() + ")";
        return new EarnResult(null,code,null,null,reason);
    }

    private EarnResult call(ReqPointEarn req, String token) {
        return apiClient.post()
                .uri(EARN_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(req)
                .exchange((request, response) -> {
                    int status = response.getStatusCode().value();
                    String body = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                    return toResult(status, body);
                });
    }

    private EarnResult toResult(int status, String body) {
        // 200·226 은 성공 계열. 226 은 바디가 비어 있을 수 있다.
        if (status == 200 || status == 226) {
            Long txId = null;
            try {
                ResPointEarn ok = objectMapper.readValue(body, ResPointEarn.class);
                txId = ok.getTxId();
            } catch (Exception ignored) {
                // txId 를 못 읽어도 적립 자체는 성공이다. 원본은 response_body 에 남는다.
            }
            return new EarnResult(status, null, txId, body, null);
        }

        String errorCode = null;
        String message = null;
        try {
            ResApiError err = objectMapper.readValue(body, ResApiError.class);
            errorCode = err.getCode();
            message = err.getMessage();
        } catch (Exception ignored) {
            // 표준 오류 바디가 아닐 수 있다. 원본만 남긴다.
        }
        return new EarnResult(status, errorCode, null, body, abbreviate(message != null ? message : body));
    }

    private String abbreviate(String s) {
        if (s == null) return null;
        return s.length() > 200 ? s.substring(0, 200) : s;
    }

    /**
     * 적립 호출의 원시 결과.
     *
     * @param httpStatus 응답 상태코드. 응답을 못 받았으면 null
     * @param errorCode  오류 바디의 code - 406 세부코드 등
     * @param txId       성공 시 트랜잭션 아이디
     * @param body       응답 원본
     * @param failReason 실패 사유 요약
     */
    public record EarnResult(Integer httpStatus, String errorCode, Long txId, String body, String failReason) {
    }
}
