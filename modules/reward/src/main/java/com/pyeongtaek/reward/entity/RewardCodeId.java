package com.pyeongtaek.reward.entity;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * reward_code 복합 PK (service_cd, reward_cd).
 */
@Getter
@NoArgsConstructor @AllArgsConstructor
@EqualsAndHashCode
public class RewardCodeId implements Serializable {

    private String serviceCd;
    private String rewardCd;
}
