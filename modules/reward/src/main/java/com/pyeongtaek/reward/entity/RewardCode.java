package com.pyeongtaek.reward.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * CityCube 발급 적립 코드와 한도. 수신 시 lnkTgt+rewardCd 조합과 amt 1회 상한 검증에 쓰고,
 * 나머지 한도는 코드 조회 API 로만 내려준다.
 */
@Entity
@Table(name = "reward_code", schema = "reward")
@IdClass(RewardCodeId.class)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class RewardCode {

    @Id
    @Column(name = "service_cd", length = 10)
    private String serviceCd;

    @Id
    @Column(name = "reward_cd", length = 20)
    private String rewardCd;

    @Column(name = "reward_nm", nullable = false, length = 100)
    private String rewardNm;

    /** 1회 적립 금액 상한. null 이면 제한 없음. */
    @Column(name = "amt_max")
    private Long amtMax;

    @Column(name = "once_amt_max")
    private Long onceAmtMax;

    @Column(name = "day_cnt_max")
    private Integer dayCntMax;

    @Column(name = "month_cnt_max")
    private Integer monthCntMax;

    @Column(name = "total_cnt_max")
    private Integer totalCntMax;

    @Column(name = "day_amt_max")
    private Long dayAmtMax;

    @Column(name = "month_amt_max")
    private Long monthAmtMax;

    /** 1회 지급 포인트 - 앱이 실제로 지급하는 양. 상한(onceAmtMax)과 다르다. */
    @Column(name = "pay_amt")
    private Long payAmt;

    @Column(name = "year_amt_max")
    private Long yearAmtMax;

    @Column(name = "year_cnt_max")
    private Integer yearCntMax;

    @Column(name = "use_yn", nullable = false, length = 1)
    private String useYn;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
