package com.pyeongtaek.reward.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.dto.reward.ReqRewardData;
import com.pyeongtaek.reward.entity.RewardActivity;
import com.pyeongtaek.reward.dto.reward.RewardDelivery;

import com.pyeongtaek.reward.entity.RewardReceiveLog;
import com.pyeongtaek.reward.enums.ResultCode;
import com.pyeongtaek.reward.repository.RewardActivityRepository;

import com.pyeongtaek.reward.repository.RewardReceiveLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RewardService {

    /** IF-G6CP-G4-R002 regDt 포맷. */
    private static final DateTimeFormatter REG_DT_FORMAT = DateTimeFormatter.ofPattern("uuuuMMddHHmmssSSS").withResolverStyle(java.time.format.ResolverStyle.STRICT);

    /** G5 미전송 상태. JPA 는 INSERT 에 모든 컬럼을 포함하므로 DB DEFAULT 대신 직접 넣는다. */
    private static final String G5_NOT_SENT = "N";


    /** reward_receive_log 컬럼 길이. 이력 저장이 길이 때문에 실패하면 안 되므로 잘라서 넣는다. */
    private static final int RESULT_DESC_MAX = 200;
    private static final int REW_ID_MAX = 100;

    private final RewardActivityRepository rewardActivityRepository;
    private final RewardReceiveLogRepository rewardReceiveLogRepository;
    private final RewardSenderClient sender;
    private final ObjectMapper objectMapper;

    /**
     * 리워드 활동 정보를 저장하고 수신 결과를 이력에 남긴다.
     * 저장 실패 시에도 원본을 남겨야 하므로 활동 저장과 이력 저장을 같은 트랜잭션으로 묶지 않는다.
     */
    public ApiResponse<RewardDelivery> receive(ReqRewardData req, String clientIp) {
        // 전체 항목은 reward_receive_log.request_body 에 원본 그대로 남는다. 여기는 추적에 필요한 값만.
        log.info("[RewardReceive] 수신 - rewId={}, actId={}, didId={}, rewardCd={}, amt={}, regDt={}",
                req.getRewId(), req.getActId(), req.getDidId(), req.getRewardCd(), req.getAmt(), req.getRegDt());
        ResultCode code;
        RewardDelivery delivery = null;
        String detail;
        try {
            RewardActivity proposed = toEntity(req);
            RewardActivity existing = findExisting(proposed);
            if (existing == null) {
                try {
                    existing = rewardActivityRepository.save(proposed);
                    log.info("[RewardReceive] 저장 완료 - rewId={}, actId={}, 접수번호={}",
                            req.getRewId(), req.getActId(), existing.getId());
                    warnIfRewIdCollision(existing);
                }
                catch (DataIntegrityViolationException e) {
                    if (!isRewardDuplicate(e)) throw e;
                    existing = findExisting(proposed);
                    if (existing == null) throw e;
                    log.info("[RewardReceive] 동시 수신된 기존 건 사용 - rewId={}, actId={}, 접수번호={}",
                            req.getRewId(), req.getActId(), existing.getId());
                }
            } else {
                log.info("[RewardReceive] 기존 접수 건 재요청 - rewId={}, actId={}, 접수번호={}, 상태={}",
                        req.getRewId(), req.getActId(), existing.getId(), existing.getSendStatus());
            }
            if (!sameRequest(existing, proposed)) {
                code = ResultCode.DUPLICATE;
                detail = "같은 rewId+actId의 기존 요청과 내용이 다릅니다";
                log.warn("[RewardReceive] 내용 충돌 - rewId={}, actId={}, 접수번호={} : {}",
                        req.getRewId(), req.getActId(), existing.getId(), detail);
            } else {
                // 저장 트랜잭션이 커밋된 다음 별도 프로세스가 해당 ID를 조회한다.
                delivery = sender.send(existing.getId());
                code = delivery.succeeded() ? ResultCode.SUCCESS
                        : "REJECTED".equals(delivery.status()) ? ResultCode.G5_REJECTED : ResultCode.SERVER_ERROR;
                detail = delivery.status() + ": " + delivery.message();
                if (code == ResultCode.SUCCESS) {
                    log.info("[RewardReceive] 적립 완료 - rewId={}, 접수번호={}, 시도={}, status={}, txId={}",
                            req.getRewId(), existing.getId(), delivery.attempts(), delivery.httpStatus(), delivery.txId());
                } else {
                    log.warn("[RewardReceive] 적립 미완료 - rewId={}, 접수번호={}, resultCode={}, 상태={}, 시도={}, status={}, code={}, 사유={}",
                            req.getRewId(), existing.getId(), code.getCode(), delivery.status(), delivery.attempts(),
                            delivery.httpStatus(), delivery.errorCode(), delivery.message());
                }
            }
        } catch (NumberFormatException | DateTimeParseException e) {
            code = ResultCode.TYPE_MISMATCH;
            detail = e.getMessage();
            log.warn("[RewardReceive] 타입 오류 rewId={} : {}", req.getRewId(), e.getMessage());
        } catch (Exception e) {
            code = ResultCode.SERVER_ERROR;
            detail = e.getMessage();
            log.error("[RewardReceive] 처리 실패 rewId={}",req.getRewId(),e);
        }
        ApiResponse<RewardDelivery> response = ApiResponse.outcome(code, delivery);
        saveLog(req,clientIp,code,abbreviate(detail),toJsonValue(response));
        return response;
    }

    private RewardActivity findExisting(RewardActivity entity) {
        return rewardActivityRepository.findByRewId(entity.getRewId()).stream()
                .filter(a -> java.util.Objects.equals(a.getActId(),entity.getActId())).findFirst().orElse(null);
    }

    /** rewId 는 프로젝트별 난수라 겹칠 수 있다. actId 가 다르면 별개 건으로 저장하되 관측을 위해 남긴다. */
    private void warnIfRewIdCollision(RewardActivity saved) {
        List<String> others = rewardActivityRepository.findByRewId(saved.getRewId()).stream()
                .filter(a -> !a.getId().equals(saved.getId())).map(RewardActivity::getActId).toList();
        if (!others.isEmpty()) {
            log.warn("[RewardReceive] rewId 충돌 - rewId={} 가 이미 있으나 actId 가 다름 (기존 actId={}, 신규 actId={})",
                    saved.getRewId(), others, saved.getActId());
        }
    }

    private boolean sameRequest(RewardActivity a, RewardActivity b) {
        return java.util.Objects.equals(a.getDidId(),b.getDidId())
                && java.util.Objects.equals(a.getLnkTgt(),b.getLnkTgt())
                && java.util.Objects.equals(a.getGrntDvn(),b.getGrntDvn())
                && java.util.Objects.equals(a.getRewardCd(),b.getRewardCd())
                && java.util.Objects.equals(a.getAmt(),b.getAmt())
                && java.util.Objects.equals(a.getActData(),b.getActData())
                && java.util.Objects.equals(a.getRegDt(),b.getRegDt());
    }

    /**
     * 요청 검증 단계에서 반려된 건의 수신 이력을 남긴다.
     * 검증 실패는 컨트롤러 진입 전에 발생하므로 {@link #receive} 를 거치지 않는다.
     */
    public void saveValidationFailLog(ReqRewardData req, String clientIp, ResultCode resultCode, String detail) {
        saveLog(req, clientIp, resultCode, abbreviate(detail));
    }

    /**
     * 인증 단계에서 차단된 요청의 수신 이력을 남긴다.
     * 본문 파싱 전이라 rewId 는 알 수 없고, 원본만 그대로 보관한다.
     */
    public void saveAuthFailLog(String requestBody, String clientIp, String detail) {
        saveRawFailLog(requestBody, clientIp, ResultCode.UNAUTHORIZED, detail);
    }

    public void saveRawFailLog(String requestBody, String clientIp, ResultCode code, String detail) {
        rewardReceiveLogRepository.save(RewardReceiveLog.builder()
                .requestBody(requestBody == null || requestBody.isEmpty() ? "(본문 없음)" : requestBody)
                .resultCode(code.getCode())
                .resultDesc(abbreviate(detail))
                .clientIp(clientIp)
                .receivedAt(LocalDateTime.now())
                .build());
    }

    private boolean isRewardDuplicate(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation) {
                return "23505".equals(violation.getSQLState())
                        && "uq_reward_activity_rew_act".equals(violation.getConstraintName());
            }
        }
        return false;
    }

    private RewardActivity toEntity(ReqRewardData req) {
        if (req.getAmt() == null || !req.getAmt().matches("[0-9]+") || Long.parseLong(req.getAmt()) <= 0) {
            throw new NumberFormatException("amt는 0보다 큰 정수여야 합니다");
        }
        return RewardActivity.builder()
                .rewId(req.getRewId())
                .actId(req.getActId())
                .actData(req.getActData())
                .didId(req.getDidId())
                .lnkTgt(req.getLnkTgt())
                .grntDvn(req.getGrntDvn())
                .rewardCd(req.getRewardCd())
                .amt(Long.parseLong(req.getAmt()))
                .regDt(LocalDateTime.parse(req.getRegDt(), REG_DT_FORMAT))
                .receivedAt(LocalDateTime.now())
                .g5Yn(G5_NOT_SENT)
                .sendStatus("PENDING")
                .sendAttempts(0)
                .build();
    }

    private void saveLog(ReqRewardData req, String clientIp, ResultCode resultCode, String detail) {
        saveLog(req,clientIp,resultCode,detail,null);
    }

    private void saveLog(ReqRewardData req, String clientIp, ResultCode resultCode, String detail, String responseBody) {
        rewardReceiveLogRepository.save(RewardReceiveLog.builder()
                .responseBody(responseBody)
                .rewId(abbreviate(req.getRewId(), REW_ID_MAX))
                .requestBody(toJson(req))
                .resultCode(resultCode.getCode())
                .resultDesc(detail)
                .clientIp(clientIp)
                .receivedAt(LocalDateTime.now())
                .build());
    }

    private String toJson(ReqRewardData req) { return toJsonValue(req); }

    private String toJsonValue(Object req) {
        try {
            return objectMapper.writeValueAsString(req);
        } catch (JsonProcessingException e) {
            return String.valueOf(req);
        }
    }

    private String abbreviate(String message) {
        return abbreviate(message, RESULT_DESC_MAX);
    }

    private String abbreviate(String message, int max) {
        if (message == null) return null;
        return message.length() > max ? message.substring(0, max) : message;
    }
}
