package com.pyeongtaek.carbon.repository;

import com.pyeongtaek.carbon.entity.StdgCarbonEmission;
import com.pyeongtaek.carbon.entity.StdgCarbonEmissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface StdgCarbonEmissionRepository
        extends JpaRepository<StdgCarbonEmission, StdgCarbonEmissionId> {

    List<StdgCarbonEmission> findByCmpttnYrOrderBySumEhqtyDesc(Short cmpttnYr);

    @Query("SELECT MAX(e.cmpttnYr) FROM StdgCarbonEmission e")
    Short findMaxYear();

    @Query("SELECT MIN(e.cmpttnYr) FROM StdgCarbonEmission e")
    Short findMinYear();

    /** 연도별 총 배출량 합산 (홈 추세 차트용) */
    @Query("SELECT e.cmpttnYr, SUM(e.sumEhqty) FROM StdgCarbonEmission e GROUP BY e.cmpttnYr ORDER BY e.cmpttnYr ASC")
    List<Object[]> sumTotalByAllYears();

    /** 연도 범위 읍면동별 배출량 합산 */
    @Query("""
            SELECT e.stdgCd, e.stdgNm,
                   SUM(e.bldgElpwrUseCbnEhqty), SUM(e.bldgGasUseCbnEhqty),
                   SUM(e.bldgHetngUseCbnEhqty), SUM(e.trspLv6CbnEhqty), SUM(e.sumEhqty)
            FROM StdgCarbonEmission e
            WHERE e.cmpttnYr BETWEEN :startYear AND :endYear
            GROUP BY e.stdgCd, e.stdgNm
            ORDER BY SUM(e.sumEhqty) DESC
            """)
    List<Object[]> sumByStdgBetweenYears(@Param("startYear") Short startYear, @Param("endYear") Short endYear);

    @Query("SELECT SUM(e.sumEhqty) FROM StdgCarbonEmission e WHERE e.cmpttnYr = :year")
    BigDecimal sumTotalByYear(@Param("year") Short year);

    @Query("SELECT SUM(e.bldgElpwrUseCbnEhqty) FROM StdgCarbonEmission e WHERE e.cmpttnYr = :year")
    BigDecimal sumElecByYear(@Param("year") Short year);

    @Query("SELECT SUM(e.bldgGasUseCbnEhqty) FROM StdgCarbonEmission e WHERE e.cmpttnYr = :year")
    BigDecimal sumGasByYear(@Param("year") Short year);

    @Query("SELECT SUM(e.bldgHetngUseCbnEhqty) FROM StdgCarbonEmission e WHERE e.cmpttnYr = :year")
    BigDecimal sumHetngByYear(@Param("year") Short year);

    @Query("SELECT SUM(e.trspLv6CbnEhqty) FROM StdgCarbonEmission e WHERE e.cmpttnYr = :year")
    BigDecimal sumTrspByYear(@Param("year") Short year);
}