package com.pyeongtaek.sendreward.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.sendreward.config.CityCubeProperties;
import com.pyeongtaek.sendreward.dto.citycube.*;
import com.pyeongtaek.sendreward.entity.*;
import com.pyeongtaek.sendreward.enums.SendResult;
import com.pyeongtaek.sendreward.repository.*;
import com.pyeongtaek.sendreward.service.CityCubeClient.EarnResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** 활동 한 건의 동기 송신. 예약 배치나 전체 미전송 건 실행은 사용하지 않는다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RewardSendService {
    @Value("${send.retry-interval-ms:3000}") private long retryIntervalMs;
    @Value("${send.max-concurrent:4}") private int maxConcurrent;

    /** G5 적립을 실제로 수행하는 연계대상. 그 밖(G1)은 호출하지 않고 준비중으로 거절한다. */
    private static final java.util.Set<String> ENABLED_SERVICES = java.util.Set.of("G3","G4");
    private static final String NOT_READY_MESSAGE = "리워드 서비스 준비중입니다";
    private java.util.concurrent.Semaphore permits;
    private final javax.sql.DataSource dataSource;
    private final RewardBatchLock lock;
    private final CityCubeProperties props;
    private final CityCubeClient client;
    private final RewardSendLogService logs;
    private final RewardActivityRepository activities;
    private final RewardSendLogRepository history;
    private final ObjectMapper mapper;

    @jakarta.annotation.PostConstruct
    void validateSettings() {
        if (retryIntervalMs < 0 || retryIntervalMs > 10000) throw new IllegalArgumentException("재시도 간격은 0~10000ms");
        if (maxConcurrent < 1) throw new IllegalArgumentException("send.max-concurrent는 양수여야 합니다");
        try {
            if (dataSource.isWrapperFor(com.zaxxer.hikari.HikariDataSource.class)
                    && dataSource.unwrap(com.zaxxer.hikari.HikariDataSource.class).getMaximumPoolSize() < maxConcurrent * 2 + 1) {
                throw new IllegalArgumentException("DB 풀은 send.max-concurrent * 2 + 1 이상이어야 합니다");
            }
        } catch (java.sql.SQLException e) { throw new IllegalStateException("DB 풀 확인 실패",e); }
        permits = new java.util.concurrent.Semaphore(maxConcurrent);
    }

    public RewardDelivery send(Long id) {
        log.info("[RewardSend] 요청 수신 - id={}", id);
        // 건별 잠금과 REQUIRES_NEW 이력이 각자 커넥션을 쓰므로 풀 고갈을 예방한다.
        if (!permits.tryAcquire()) {
            log.warn("[RewardSend] 동시 처리 한도 초과 - id={}, 한도={}", id, maxConcurrent);
            return new RewardDelivery(id,"PROCESSING",0,null,
                    "SENDER_BUSY",null,null,"송신 모듈 처리 중; 동일 요청으로 결과 확인 필요");
        }
        try { return lock.run(id, () -> deliver(id)); }
        catch (org.springframework.web.server.ResponseStatusException e) {
            log.warn("[RewardSend] 활동 없음 - id={}", id);
            throw e;
        } catch (RuntimeException e) {
            log.error("[RewardSend] 처리 오류 - id={}", id, e);
            throw e;
        }
        finally { permits.release(); }
    }

    private RewardDelivery deliver(Long id) {
        RewardActivity activity = activities.findById(id).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        var success = history.findFirstByActivityIdAndSendResultOrderByAttemptNoDesc(id, SendResult.SUCCESS);
        if (success.isPresent()) {
            log.info("[RewardSend] 성공 이력이 있는 건 - 재전송 없이 결과 반환 id={}, rewId={}", id, activity.getRewId());
            logs.close(id, "SUCCESS");
            return result(id, "SUCCESS", activity.getSendAttempts(), success.get());
        }
        var last = history.findFirstByActivityIdOrderByAttemptNoDesc(id).orElse(null);
        if (java.util.Set.of("SUCCESS","REJECTED","EXHAUSTED").contains(activity.getSendStatus())) {
            log.info("[RewardSend] 이미 종료된 건 - 재전송 없이 결과 반환 id={}, rewId={}, 상태={}", id, activity.getRewId(), activity.getSendStatus());
            return result(id, activity.getSendStatus(), activity.getSendAttempts(), last);
        }
        // 결과 확정 직후 장애가 나도 명확한 거절을 다시 보내지 않는다.
        if (last != null && java.util.Set.of(SendResult.FAIL, SendResult.LIMIT, SendResult.NO_USER).contains(last.getSendResult())) {
            logs.close(id,"REJECTED");
            return result(id,"REJECTED",activity.getSendAttempts(),last);
        }
        if (activity.getSendAttempts() >= 3) {
            logs.close(id,"EXHAUSTED");
            return result(id,"EXHAUSTED",activity.getSendAttempts(),last);
        }
        ReqPointEarn request = request(activity);
        for (int attempt = activity.getSendAttempts() + 1; attempt <= 3; attempt++) {
            String json;
            try { json = mapper.writeValueAsString(request); }
            catch (Exception e) { throw new IllegalStateException("요청 JSON 생성 실패",e); }
            RewardSendLog row = logs.startAttempt(activity,attempt,request.getTime(),json);
            // 최초 time 할당까지 커밋된 원본과 정확히 같은 요청을 보낸다.
            try { request = mapper.readValue(row.getRequestBody(),ReqPointEarn.class); }
            catch (Exception e) { throw new IllegalStateException("선기록 요청 복원 실패",e); }
            EarnResult response = !ENABLED_SERVICES.contains(activity.getLnkTgt()) ? notReady(activity)
                    : valid(request) ? client.earn(request)
                    : new EarnResult(400,"LOCAL_VALIDATION",null,null,"필수 적립 값 누락 또는 금액/시간 오류");
            SendResult verdict = judge(response);
            logs.finishAttempt(row.getLogId(),id,verdict,response);
            String state = verdict == SendResult.SUCCESS ? "SUCCESS"
                    : verdict == SendResult.RETRY ? (attempt == 3 ? "EXHAUSTED" : "PROCESSING") : "REJECTED";
            RewardDelivery outcome = new RewardDelivery(id,state,attempt,response.httpStatus(),response.errorCode(),
                    response.txId(),response.body(),response.failReason());
            if (verdict == SendResult.SUCCESS) {
                log.info("[RewardSend] 적립 성공 - id={}, rewId={}, 시도={}/3, status={}, txId={}",
                        id, activity.getRewId(), attempt, response.httpStatus(), response.txId());
            } else {
                log.warn("[RewardSend] 적립 {} - id={}, rewId={}, 시도={}/3, status={}, code={}, 사유={}, 응답={}",
                        verdict, id, activity.getRewId(), attempt, response.httpStatus(), response.errorCode(),
                        response.failReason(), response.body());
            }
            if (verdict == SendResult.RETRY && attempt == 3) {
                log.warn("[RewardSend] 재시도 3회 모두 실패 - id={}, rewId={}", id, activity.getRewId());
            }
            if (verdict != SendResult.RETRY || attempt == 3) return outcome;
            try { Thread.sleep(retryIntervalMs); }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return outcome; // 마지막 시도 결과는 이미 커밋됨. 다음 동일 요청에서 남은 횟수만 사용한다.
            }
        }
        throw new IllegalStateException("도달할 수 없는 시도 횟수");
    }

    /**
     * 아직 연계하지 않는 사업. G5 를 호출하지 않고 성공으로 확정한다.
     * 송신측이 실패로 보고 재전송하지 않도록 200 계열(226)로 돌려주되, 실제 적립은 일어나지 않는다.
     * 200 을 쓰면 수신 모듈이 message 를 "적립 성공" 으로 덮어써 사유가 가려지므로 226 을 쓴다.
     * 적립된 건과 구분하려면 error_code = SERVICE_NOT_READY 로 조회한다.
     */
    private EarnResult notReady(RewardActivity a) {
        log.warn("[RewardSend] 미연계 사업 - G5 미호출, 성공 응답 반환 id={}, rewId={}, lnkTgt={}",
                a.getId(), a.getRewId(), a.getLnkTgt());
        return new EarnResult(226,"SERVICE_NOT_READY",null,"{\"serviceNotReady\":true}",NOT_READY_MESSAGE);
    }

    private ReqPointEarn request(RewardActivity a) {
        var first = history.findFirstByActivityIdOrderByAttemptNoAsc(a.getId());
        if (a.getSendAttempts() > 0 || first.isPresent()) {
            RewardSendLog original = first.orElseThrow(() -> new IllegalStateException("최초 요청 이력 없음"));
            try {
                ReqPointEarn req = mapper.readValue(original.getRequestBody(),ReqPointEarn.class);
                if (req == null || original.getEarnTime() == null || req.getTime() != original.getEarnTime()
                        || !a.getId().equals(req.getTransferId())) throw new IllegalStateException("최초 요청 이력 불일치");
                return req;
            } catch (Exception e) { throw new IllegalStateException("최초 요청 복원 실패",e); }
        }
        return ReqPointEarn.builder().tenantCd(props.getTenantCd()).userDid(a.getDidId())
                .serviceCd(StringUtils.hasText(props.getServiceCd()) ? props.getServiceCd() : a.getLnkTgt())
                .rewardCd(a.getRewardCd()).amt(a.getAmt() == null ? 0 : a.getAmt())
                .time(System.currentTimeMillis()).extRefKey(a.getRewId()).transferId(a.getId()).build();
    }

    private boolean valid(ReqPointEarn r) {
        return StringUtils.hasText(r.getTenantCd()) && StringUtils.hasText(r.getUserDid())
                && StringUtils.hasText(r.getServiceCd()) && StringUtils.hasText(r.getRewardCd())
                && r.getAmt() > 0 && r.getTime() > 0;
    }

    private SendResult judge(EarnResult r) {
        Integer status = r.httpStatus();
        if (status == null) {
            return java.util.Set.of("TIMEOUT","NETWORK_ERROR","NO_RESPONSE","TOKEN_TIMEOUT","TOKEN_NETWORK")
                    .contains(r.errorCode() == null ? "NO_RESPONSE" : r.errorCode()) ? SendResult.RETRY : SendResult.FAIL;
        }
        if ("TOKEN_ISSUE_FAILED".equals(r.errorCode())) {
            return status == 408 || status == 429 || status == 424 || status >= 500 && status <= 599
                    ? SendResult.RETRY : SendResult.FAIL;
        }
        if (status == 200 || status == 226) return SendResult.SUCCESS;
        if (status == 408 || status == 429 || status == 424 || status >= 500 && status <= 599) return SendResult.RETRY;
        if (status == 400 && r.failReason() != null && r.failReason().startsWith("적립 한도 초과")) return SendResult.LIMIT;
        if (status == 404 && "유저를 찾을 수 없습니다".equals(r.failReason())) return SendResult.NO_USER;
        return SendResult.FAIL;
    }

    private RewardDelivery result(Long id, String state, int attempts, RewardSendLog row) {
        if (row == null || row.getSendResult() == SendResult.SENDING) {
            return new RewardDelivery(id,state,attempts,null,"RESULT_UNKNOWN",null,null,"확정된 G5 응답 없음");
        }
        return new RewardDelivery(id,state,attempts,row.getHttpStatus(),row.getErrorCode(),row.getTxId(),row.getResponseBody(),row.getFailReason());
    }
}
