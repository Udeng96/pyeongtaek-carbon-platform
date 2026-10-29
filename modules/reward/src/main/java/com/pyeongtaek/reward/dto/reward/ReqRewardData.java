package com.pyeongtaek.reward.dto.reward;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

/**
 * IF-G6CP-G4-R002 송신(요청) Message. 9개 항목 모두 필수.
 */
@Getter
public class ReqRewardData {

    /** 명세는 10자지만 실제로는 더 길게 온다. 50자까지 받는다. */
    @NotBlank
    @Size(max = 50)
    private String rewId;

    @NotBlank
    @Size(max = 10)
    private String actId;

    @NotBlank
    @Size(max = 100)
    private String actData;

    /** 명세는 20자지만 CityCube DID(did:example:synthetic-user-0001)가 그대로 들어온다. 100자까지 받는다. */
    @NotBlank
    @Size(max = 100)
    private String didId;

    @NotBlank
    @Size(max = 10)
    private String lnkTgt;

    @NotBlank
    @Size(max = 10)
    private String grntDvn;

    /** 리워드 코드 - G5(CityCube)로부터 전달받은 적립 코드. 예: CHECK_HEALTH */
    @NotBlank
    @Size(max = 20)
    private String rewardCd;

    @NotBlank
    @Size(max = 10)
    private String amt;

    @NotBlank
    @Size(max = 17)
    private String regDt;
}
