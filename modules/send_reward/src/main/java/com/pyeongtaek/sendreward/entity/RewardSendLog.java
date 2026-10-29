package com.pyeongtaek.sendreward.entity;

import com.pyeongtaek.sendreward.enums.SendResult;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * CityCube 포인트 적립 송신 이력. 시도마다 한 행이다.
 */
@Entity
@Table(name = "reward_send_log", schema = "reward")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class RewardSendLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long logId;

    /** reward_activity.id. point/earn 의 transferId 로도 나간다. FK 는 걸지 않는다. */
    @Column(name = "activity_id", nullable = false)
    private Long activityId;

    @Column(name = "rew_id", nullable = false, length = 50)
    private String rewId;

    /** 해당 리워드의 몇 번째 시도인지. 1부터. */
    @Column(name = "attempt_no", nullable = false)
    private Integer attemptNo;

    /** 보낸 요청의 time. 재시도는 attempt_no = 1 행의 값을 그대로 재사용한다. */
    @Column(name = "earn_time", nullable = false)
    private Long earnTime;

    @Column(name = "request_body", nullable = false, columnDefinition = "text")
    private String requestBody;

    /** 타임아웃·네트워크 오류로 응답을 못 받으면 null. */
    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "error_code", length = 20)
    private String errorCode;

    @Column(name = "tx_id")
    private Long txId;

    @Column(name = "response_body", columnDefinition = "text")
    private String responseBody;

    @Enumerated(EnumType.STRING)
    @Column(name = "send_result", nullable = false, length = 10)
    private SendResult sendResult;

    @Column(name = "fail_reason", length = 200)
    private String failReason;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;
}
