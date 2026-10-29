package com.pyeongtaek.carbon.repository.krems;

import com.pyeongtaek.carbon.entity.krems.KremsStatHourly;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface KremsStatHourlyRepository extends JpaRepository<KremsStatHourly, Long> {

    @Query("SELECT k FROM KremsStatHourly k WHERE k.sumDt >= :start AND k.sumDt < :end")
    List<KremsStatHourly> findByDateRange(LocalDateTime start, LocalDateTime end);

    /** plant_seq 별 pow_gen 합산 (daily/monthly 집계용) */
    @Query("SELECT k.plantSeq AS plantSeq, SUM(k.powGen) AS powGen " +
           "FROM KremsStatHourly k WHERE k.sumDt >= :start AND k.sumDt < :end " +
           "GROUP BY k.plantSeq")
    List<PlantPowGenProjection> sumPowGenByDateRange(@Param("start") LocalDateTime start,
                                                      @Param("end") LocalDateTime end);

    interface PlantPowGenProjection {
        Integer getPlantSeq();
        java.math.BigDecimal getPowGen();
    }

    @Transactional
    @Modifying
    @Query("DELETE FROM KremsStatHourly k WHERE k.sumDt >= :start AND k.sumDt < :end")
    void deleteByDateRange(LocalDateTime start, LocalDateTime end);
}
