package com.pyeongtaek.sendreward.dto.citycube;

import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

/**
 * POST [플랫폼주소]/user/open/v1/point/earn 요청.
 */
@Getter
@Builder
@Jacksonized
public class ReqPointEarn {

    private final String tenantCd;
    private final String userDid;
    private final String serviceCd;
    private final String rewardCd;
    private final long amt;

    /**
     * 적립 요청 시간(Unix ms). CityCube 는 (userDid, serviceCd, amt, time) 이 같으면
     * 중복으로 판정한다. 재시도 시 갱신하면 판정을 피해가 이중 적립이 되므로 최초 값을 재사용한다.
     */
    private final long time;

    /** 외부 적립 참조 키. 리워드의 rewId - CityCube 원장에 남아 G4 와 대조할 수 있다. */
    private final String extRefKey;

    /** 적립 요청 아이디. 우리 접수번호(reward_activity.id). */
    private final Long transferId;
}
