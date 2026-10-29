package com.pyeongtaek.sendreward.service;

import com.pyeongtaek.sendreward.dto.citycube.RewardDelivery;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.function.Supplier;

/** 건별 DB 잠금. 여러 인스턴스/동시 재요청도 동일 건을 함께 송신하지 않는다. */
@Service
@RequiredArgsConstructor
public class RewardBatchLock {
    private final EntityManager entityManager;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RewardDelivery run(Long activityId, Supplier<RewardDelivery> action) {
        boolean acquired = Boolean.TRUE.equals(entityManager.createNativeQuery(
                "SELECT pg_try_advisory_xact_lock(:id)").setParameter("id", activityId).getSingleResult());
        return acquired ? action.get() : new RewardDelivery(activityId,"PROCESSING",0,null,
                "IN_PROGRESS",null,null,"동일 리워드 처리 중");
    }
}
