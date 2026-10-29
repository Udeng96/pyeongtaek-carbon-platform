package com.pyeongtaek.sendreward.repository;

import com.pyeongtaek.sendreward.entity.RewardSendLog;
import com.pyeongtaek.sendreward.enums.SendResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RewardSendLogRepository extends JpaRepository<RewardSendLog, Long> {

    int countByActivityId(Long activityId);
    Optional<RewardSendLog> findFirstByActivityIdOrderByAttemptNoDesc(Long activityId);
    Optional<RewardSendLog> findFirstByActivityIdAndSendResultOrderByAttemptNoDesc(Long activityId, SendResult result);

    /** 최초 시도. 재시도 때 여기의 earnTime 을 그대로 재사용한다. */
    Optional<RewardSendLog> findFirstByActivityIdOrderByAttemptNoAsc(Long activityId);

    boolean existsByActivityIdAndSendResult(Long activityId, SendResult sendResult);
}
