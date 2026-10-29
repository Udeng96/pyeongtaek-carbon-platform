package com.pyeongtaek.reward.repository;

import com.pyeongtaek.reward.entity.TokenIssueLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface TokenIssueLogRepository extends JpaRepository<TokenIssueLog, Long> {

    /** 발급 시각이 기준보다 오래된 이력을 삭제하고 삭제 건수를 반환한다. */
    @Modifying
    @Query("delete from TokenIssueLog t where t.issuedAt < :threshold")
    int deleteIssuedBefore(@Param("threshold") LocalDateTime threshold);
}
