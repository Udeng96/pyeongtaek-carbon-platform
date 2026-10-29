package com.pyeongtaek.carbon.repository.bems;

import com.pyeongtaek.carbon.entity.bems.BemsStatMonthly;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

public interface BemsStatMonthlyRepository extends JpaRepository<BemsStatMonthly, Long> {

    List<BemsStatMonthly> findByValDateAndStatType(String valDate, String statType);

    /** 이미 적재된 (월, 종류) 조합 — 기동 시 빠진 것을 가려내는 데 쓴다 */
    @Query("SELECT DISTINCT CONCAT(b.valDate, ':', b.statType) FROM BemsStatMonthly b")
    List<String> findDistinctMonthAndType();

    /** 기간 내 평택 건물·전 종류 사용량 합계. 생산(태양광)이 평택만이라 소비도 평택만 센다. */
    @Query(value = """
            SELECT COALESCE(SUM(b.val), 0) FROM g1.bems_stat_monthly b
            JOIN g1.bems_complex c ON c.complex_code = b.complex_code
            WHERE b.val_date >= :fromYm AND b.val_date <= :toYm
              AND c.addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
            """, nativeQuery = true)
    BigDecimal sumPyeongtaekValByYearMonthRange(String fromYm, String toYm);

    @Transactional
    @Modifying
    @Query("DELETE FROM BemsStatMonthly b WHERE b.valDate = :valDate AND b.statType = :statType")
    void deleteByValDateAndStatType(String valDate, String statType);
}
