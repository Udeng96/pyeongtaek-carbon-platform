package com.pyeongtaek.reward.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * G4 리워드 활동 정보 수신 데이터 (IF-G6CP-G4-R002).
 */
@Entity
@Table(name = "reward_activity", schema = "reward",
        uniqueConstraints = @UniqueConstraint(name = "uq_reward_activity_rew_act", columnNames = {"rew_id", "act_id"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class RewardActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 명세는 10자지만 실제로는 더 길게 온다. 50자까지 받는다. */
    @Column(name = "rew_id", nullable = false, length = 50)
    private String rewId;

    @Column(name = "act_id", nullable = false, length = 10)
    private String actId;

    @Column(name = "act_data", nullable = false, length = 100)
    private String actData;

    /** 명세는 20자지만 CityCube DID(did:example:synthetic-user-0001)가 그대로 들어온다. 100자까지 받는다. */
    @Column(name = "did_id", nullable = false, length = 100)
    private String didId;

    @Column(name = "lnk_tgt", nullable = false, length = 10)
    private String lnkTgt;

    @Column(name = "grnt_dvn", nullable = false, length = 10)
    private String grntDvn;

    /** CityCube 적립 코드. 요청에서는 필수지만 필수화 이전에 받은 건은 null 이다. 최장 CARBON_CHALLENGE(16자). */
    @Column(name = "reward_cd", length = 30)
    private String rewardCd;

    @Column(name = "amt", nullable = false)
    private Long amt;

    @Column(name = "reg_dt", nullable = false)
    private LocalDateTime regDt;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    /** G5 처리 종료 여부. N 은 대기, Y 는 성공 또는 재시도 없는 종료. 성공 여부는 송신 이력으로 확인한다. */
    @Column(name = "g5_yn", nullable = false, length = 1)
    private String g5Yn;

    /** PENDING / PROCESSING / SUCCESS / REJECTED / EXHAUSTED. Y는 SUCCESS에만 사용한다. */
    @Column(name = "send_status", nullable = false, length = 20)
    private String sendStatus;

    /** 전송 직전 선기록과 함께 증가하며 프로세스가 재시작해도 초기화하지 않는다. */
    @Column(name = "send_attempts", nullable = false)
    private Integer sendAttempts;
}
