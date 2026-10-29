package com.pyeongtaek.carbon.repository.krems;

import com.pyeongtaek.carbon.entity.krems.KremsStatDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface KremsStatDailyRepository extends JpaRepository<KremsStatDaily, Long> {

    @Query("SELECT k FROM KremsStatDaily k WHERE k.sumDt >= :start AND k.sumDt < :end")
    List<KremsStatDaily> findByDateRange(LocalDateTime start, LocalDateTime end);

    @Transactional
    @Modifying
    @Query("DELETE FROM KremsStatDaily k WHERE k.sumDt >= :start AND k.sumDt < :end")
    void deleteByDateRange(LocalDateTime start, LocalDateTime end);
}
