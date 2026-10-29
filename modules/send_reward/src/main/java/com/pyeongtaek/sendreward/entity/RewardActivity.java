package com.pyeongtaek.sendreward.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * G4 리워드 활동 정보. {@code ../reward} 가 수신해 저장한 원본이다.
 * 이 모듈은 읽기와 {@code g5_yn} 갱신만 한다. 삽입·삭제하지 않는다.
 */
@Entity
@Table(name = "reward_activity", schema = "reward")
@Getter
public class RewardActivity {

    @Id
    private Long id;

    @Column(name = "rew_id")
    private String rewId;

    @Column(name = "act_id")
    private String actId;

    @Column(name = "act_data")
    private String actData;

    /** CityCube DID 원본. point/earn 의 userDid 로 변환 없이 나간다. */
    @Column(name = "did_id")
    private String didId;

    /** 연계대상 G1~G4. point/earn 의 serviceCd 로 나간다. */
    @Column(name = "lnk_tgt")
    private String lnkTgt;

    @Column(name = "grnt_dvn")
    private String grntDvn;

    /** CityCube 적립 코드. point/earn 의 rewardCd 로 그대로 나간다. 없을 수 있다. */
    @Column(name = "reward_cd")
    private String rewardCd;

    @Column(name = "amt")
    private Long amt;

    @Column(name = "reg_dt")
    private LocalDateTime regDt;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    /** G5 처리 종료 여부. N 은 대기, Y 는 성공 또는 재시도 없는 종료. 성공 여부는 송신 이력으로 확인한다. */
    @Column(name = "g5_yn")
    private String g5Yn;

    /** PENDING / PROCESSING / SUCCESS / REJECTED / EXHAUSTED. Y는 SUCCESS에만 사용한다. */
    @Column(name = "send_status", nullable = false, length = 20)
    private String sendStatus;

    /** 전송 직전 선기록과 함께 증가하며 프로세스가 재시작해도 초기화하지 않는다. */
    @Column(name = "send_attempts", nullable = false)
    private Integer sendAttempts;
}
