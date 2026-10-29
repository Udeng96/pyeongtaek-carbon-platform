package com.pyeongtaek.reward.service;

import com.pyeongtaek.reward.dto.auth.ReqLogin;
import com.pyeongtaek.reward.dto.auth.ResTokens;
import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.entity.TokenIssueLog;
import com.pyeongtaek.reward.enums.ResultCode;
import com.pyeongtaek.reward.repository.TokenIssueLogRepository;
import com.pyeongtaek.reward.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** IF-G6CP-G4-R001 응답의 token_type 고정값. */
    private static final String TOKEN_TYPE = "bearer";

    /** token_issue_log 컬럼 길이. 이력 저장이 길이 때문에 실패하면 안 되므로 잘라서 넣는다. */
    private static final int RESULT_DESC_MAX = 200;
    private static final int USER_ID_MAX = 50;

    @Value("${reward.client.user-id}")
    private String clientUserId;

    @Value("${reward.client.user-pw}")
    private String clientUserPw;

    /** 발급 이력 보존 기간(일). 지난 이력은 스케줄러가 삭제한다. */
    @Value("${reward.cleanup.token-issue-log-retention-days}")
    private int retentionDays;

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenIssueLogRepository tokenIssueLogRepository;

    /**
     * 명세에 고정된 계정으로만 토큰을 발급한다.
     * 발급 성공·실패를 모두 이력에 남긴다.
     */
    public ApiResponse<ResTokens> login(ReqLogin req, String clientIp) {
        if (!clientUserId.equals(req.getUser_id()) || !clientUserPw.equals(req.getUser_pw())) {
            log.warn("[Auth] 토큰 발급 거부 - 계정 불일치 user_id={}, ip={}", req.getUser_id(), clientIp);
            saveLog(req.getUser_id(), null, null, ResultCode.UNAUTHORIZED, "계정 불일치", clientIp);
            return ApiResponse.fail(ResultCode.UNAUTHORIZED);
        }

        String token = jwtTokenProvider.createAccessToken(req.getUser_id());
        LocalDateTime expiresAt = jwtTokenProvider.getExpiresAt(token);

        log.info("[Auth] 토큰 발급 - user_id={}, 만료={}, ip={}", req.getUser_id(), expiresAt, clientIp);
        saveLog(req.getUser_id(), token, expiresAt, ResultCode.SUCCESS, ResultCode.SUCCESS.getDesc(), clientIp);

        return ApiResponse.success(new ResTokens(token, TOKEN_TYPE, jwtTokenProvider.getExpireTime(token)));
    }

    // ── 스케줄: 매일 새벽 3시 — 보존기간이 지난 발급 이력 삭제 ──────────────
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanupIssueLog() {
        LocalDateTime threshold = LocalDateTime.now().minusDays(retentionDays);
        log.info("[Auth] 토큰 발급 이력 정리 시작 - 기준 {} ({}일 보존)", threshold, retentionDays);
        int deleted = tokenIssueLogRepository.deleteIssuedBefore(threshold);
        log.info("[Auth] 토큰 발급 이력 정리 완료 - {}건 삭제", deleted);
    }

    /** 요청 검증 단계에서 반려된 발급 요청의 이력을 남긴다. */
    public void saveValidationFailLog(ReqLogin req, String clientIp, ResultCode resultCode, String detail) {
        saveLog(req.getUser_id(), null, null, resultCode, detail, clientIp);
    }

    private void saveLog(String userId, String token, LocalDateTime expiresAt,
                         ResultCode resultCode, String detail, String clientIp) {
        tokenIssueLogRepository.save(TokenIssueLog.builder()
                .userId(abbreviate(userId, USER_ID_MAX))
                .token(token)
                .issuedAt(LocalDateTime.now())
                .expiresAt(expiresAt)
                .resultCode(resultCode.getCode())
                .resultDesc(abbreviate(detail))
                .clientIp(clientIp)
                .build());
    }

    private String abbreviate(String message) {
        return abbreviate(message, RESULT_DESC_MAX);
    }

    private String abbreviate(String message, int max) {
        if (message == null) return null;
        return message.length() > max ? message.substring(0, max) : message;
    }
}
