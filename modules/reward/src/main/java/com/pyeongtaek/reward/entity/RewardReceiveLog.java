package com.pyeongtaek.reward.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * G4 리워드 데이터 수신 이력 및 응답 결과.
 * 저장에 실패한 요청도 원본을 남긴다.
 */
@Entity
@Table(name = "reward_receive_log", schema = "reward")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class RewardReceiveLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long logId;

    /** 허용치(50자)를 넘겨 반려한 값도 기록해야 하므로 더 넓게 잡는다. */
    @Column(name = "rew_id", length = 100)
    private String rewId;

    @Column(name = "request_body", nullable = false, columnDefinition = "text")
    private String requestBody;

    /** 최초 요청자에게 반환한 최종 적립 결과. */
    @Column(name = "response_body", columnDefinition = "text")
    private String responseBody;

    @Column(name = "result_code", nullable = false, length = 10)
    private String resultCode;

    @Column(name = "result_desc", length = 200)
    private String resultDesc;

    @Column(name = "client_ip", length = 45)
    private String clientIp;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;
}
