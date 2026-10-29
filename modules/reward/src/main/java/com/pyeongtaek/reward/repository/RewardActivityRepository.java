package com.pyeongtaek.reward.repository;

import com.pyeongtaek.reward.entity.RewardActivity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RewardActivityRepository extends JpaRepository<RewardActivity, Long> {

    /**
     * 같은 rewId 로 저장된 건들.
     * 프로젝트마다 난수로 rewId 를 만들기 때문에 서로 다른 리워드가 같은 값을 가질 수 있다.
     * 중복 판정은 actId 까지 함께 봐야 한다.
     */
    List<RewardActivity> findByRewId(String rewId);
}
