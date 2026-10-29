package com.pyeongtaek.sendreward.service;

import com.pyeongtaek.sendreward.entity.RewardActivity;
import com.pyeongtaek.sendreward.entity.RewardSendLog;
import com.pyeongtaek.sendreward.enums.SendResult;
import com.pyeongtaek.sendreward.repository.RewardActivityRepository;
import com.pyeongtaek.sendreward.repository.RewardSendLogRepository;
import com.pyeongtaek.sendreward.service.CityCubeClient.EarnResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDateTime;

/**
 * 송신 이력 기록과 전송여부 갱신.
 *
 * <p>{@link RewardSendService} 와 나눠 둔 이유는 트랜잭션 경계 때문이다.
 * 선기록은 <b>전송 전에 커밋돼야</b> 의미가 있는데, 호출부와 같은 트랜잭션에 묶이면
 * 전송이 끝날 때까지 커밋되지 않아 그 사이에 프로세스가 죽으면 earn_time 이 사라진다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RewardSendLogService {

    private static final int FAIL_REASON_MAX = 200;
    private static final int ERROR_CODE_MAX = 20;

    private final jakarta.persistence.EntityManager entityManager;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;
    private final RewardSendLogRepository sendLogRepository;
    private final RewardActivityRepository activityRepository;

    /** 전송 직전 선기록. 이 행이 커밋된 뒤에 전송해야 earn_time 이 유실되지 않는다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RewardSendLog startAttempt(RewardActivity activity, int attemptNo, long earnTime, String requestBody) {
        if (attemptNo > 3 || activityRepository.start(activity.getId(), attemptNo, attemptNo - 1) != 1) {
            throw new IllegalStateException("시도 횟수 또는 처리 상태 불일치");
        }
        if (attemptNo == 1) {
            // 서로 다른 활동도 동일 user/service/amount/time으로 겹치지 않도록 최초 time을 짧게 직렬화한다.
            entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(-70620268083)").getSingleResult();
            long previousTime = ((Number) entityManager.createNativeQuery(
                    "SELECT coalesce(max(earn_time),0) FROM reward.reward_send_log").getSingleResult()).longValue();
            earnTime = Math.max(System.currentTimeMillis(), previousTime + 1);
            try {
                var json = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(requestBody);
                json.put("time", earnTime);
                requestBody = mapper.writeValueAsString(json);
            } catch (Exception e) { throw new IllegalStateException("최초 요청 time 기록 실패",e); }
        }
        return sendLogRepository.save(RewardSendLog.builder()
                .activityId(activity.getId())
                .rewId(activity.getRewId())
                .attemptNo(attemptNo)
                .earnTime(earnTime)
                .requestBody(requestBody)
                .sendResult(SendResult.SENDING)
                .sentAt(LocalDateTime.now())
                .build());
    }

    /** 응답을 받아 선기록 행을 확정한다. SUCCESS만 Y이며 나머지는 N이다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finishAttempt(Long logId, Long activityId, SendResult result, EarnResult earn) {
        RewardSendLog log = sendLogRepository.findById(logId).orElseThrow();
        log.setSendResult(result);
        log.setHttpStatus(earn.httpStatus());
        // 외부 code 길이가 늘어나도 결과 확정이 롤백되지 않게 한다. 원문은 response_body 에 보존한다.
        log.setErrorCode(abbreviate(earn.errorCode(), ERROR_CODE_MAX));
        log.setTxId(earn.txId());
        log.setResponseBody(earn.body());
        log.setFailReason(abbreviate(earn.failReason()));

        String status = result == SendResult.SUCCESS ? "SUCCESS"
                : result == SendResult.RETRY ? (log.getAttemptNo() >= 3 ? "EXHAUSTED" : "PROCESSING") : "REJECTED";
        finish(activityId, status);
    }

    /** 결과 저장 직전 장애 등으로 남은 상태도 재호출 시 횟수 상한을 넘기지 않는다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void close(Long activityId, String status) { finish(activityId, status); }

    private void finish(Long activityId, String status) {
        if (activityRepository.finish(activityId, status, "SUCCESS".equals(status) ? "Y" : "N") != 1) {
            throw new IllegalStateException("활동을 찾을 수 없습니다: " + activityId);
        }
    }

    private String abbreviate(String s) {
        return abbreviate(s, FAIL_REASON_MAX);
    }

    private String abbreviate(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }
}
