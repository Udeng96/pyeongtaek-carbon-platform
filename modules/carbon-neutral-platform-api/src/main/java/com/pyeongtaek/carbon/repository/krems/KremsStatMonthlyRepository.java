package com.pyeongtaek.carbon.repository.krems;

import com.pyeongtaek.carbon.entity.krems.KremsStatMonthly;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface KremsStatMonthlyRepository extends JpaRepository<KremsStatMonthly, Long> {

    @Query("SELECT k FROM KremsStatMonthly k WHERE k.sumDt >= :start AND k.sumDt < :end")
    List<KremsStatMonthly> findByDateRange(LocalDateTime start, LocalDateTime end);

    /** 이미 적재된 월 (월 1일 00:00) — 기동 시 빠진 달을 가려내는 데 쓴다 */
    @Query("SELECT DISTINCT k.sumDt FROM KremsStatMonthly k")
    List<LocalDateTime> findDistinctSumDt();

    /** 기간 내 총 발전량 (Wh) */
    @Query("SELECT COALESCE(SUM(k.powGen), 0) FROM KremsStatMonthly k " +
           "WHERE k.sumDt >= :start AND k.sumDt < :end")
    BigDecimal sumPowGenByDateRange(LocalDateTime start, LocalDateTime end);

    @Transactional
    @Modifying
    @Query("DELETE FROM KremsStatMonthly k WHERE k.sumDt >= :start AND k.sumDt < :end")
    void deleteByDateRange(LocalDateTime start, LocalDateTime end);
}
