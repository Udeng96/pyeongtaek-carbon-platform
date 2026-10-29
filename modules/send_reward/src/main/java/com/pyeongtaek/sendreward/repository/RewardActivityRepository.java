package com.pyeongtaek.sendreward.repository;

import com.pyeongtaek.sendreward.entity.RewardActivity;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface RewardActivityRepository extends JpaRepository<RewardActivity, Long> {
    @Modifying
    @Query("UPDATE RewardActivity a SET a.sendStatus=:status, a.g5Yn=:yn WHERE a.id=:id")
    int finish(@Param("id") Long id, @Param("status") String status, @Param("yn") String yn);

    @Modifying
    @Query("UPDATE RewardActivity a SET a.sendStatus='PROCESSING', a.sendAttempts=:attempt WHERE a.id=:id AND a.sendAttempts=:previous AND a.sendStatus IN ('PENDING','PROCESSING') AND a.g5Yn='N'")
    int start(@Param("id") Long id, @Param("attempt") int attempt, @Param("previous") int previous);
}
