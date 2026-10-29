package com.pyeongtaek.reward.repository;

import com.pyeongtaek.reward.entity.RewardReceiveLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RewardReceiveLogRepository extends JpaRepository<RewardReceiveLog, Long> {
}
