package com.pyeongtaek.reward.repository;

import com.pyeongtaek.reward.entity.RewardCode;
import com.pyeongtaek.reward.entity.RewardCodeId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RewardCodeRepository extends JpaRepository<RewardCode, RewardCodeId> {

    List<RewardCode> findByServiceCdOrderByRewardCd(String serviceCd);
}
