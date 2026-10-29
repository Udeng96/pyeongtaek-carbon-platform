package com.pyeongtaek.reward.dto.reward;

import com.pyeongtaek.reward.entity.RewardCode;
import lombok.Builder;
import lombok.Getter;

/**
 * 적립 코드 조회 응답. 한도 값이 없으면 null 이다.
 */
@Getter
@Builder
public class ResRewardCode {

    private final String serviceCd;
    private final String rewardCd;
    private final String rewardNm;
    /** amt 상한. 수신 시 1회 적립 금액 검증에 쓴다 */
    private final Long amtMax;
    private final Long onceAmtMax;
    private final Integer dayCntMax;
    private final Integer monthCntMax;
    private final Integer totalCntMax;
    private final Long dayAmtMax;
    private final Long monthAmtMax;
    /** 1회 지급 포인트. 상한이 아니라 실제 지급량 */
    private final Long payAmt;
    private final Long yearAmtMax;
    private final Integer yearCntMax;
    private final String useYn;

    public static ResRewardCode from(RewardCode code) {
        return ResRewardCode.builder()
                .serviceCd(code.getServiceCd())
                .rewardCd(code.getRewardCd())
                .rewardNm(code.getRewardNm())
                .amtMax(code.getAmtMax())
                .onceAmtMax(code.getOnceAmtMax())
                .dayCntMax(code.getDayCntMax())
                .monthCntMax(code.getMonthCntMax())
                .totalCntMax(code.getTotalCntMax())
                .dayAmtMax(code.getDayAmtMax())
                .monthAmtMax(code.getMonthAmtMax())
                .payAmt(code.getPayAmt())
                .yearAmtMax(code.getYearAmtMax())
                .yearCntMax(code.getYearCntMax())
                .useYn(code.getUseYn())
                .build();
    }
}
