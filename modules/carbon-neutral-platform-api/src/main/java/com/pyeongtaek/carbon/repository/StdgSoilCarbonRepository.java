package com.pyeongtaek.carbon.repository;

import com.pyeongtaek.carbon.entity.StdgSoilCarbon;
import com.pyeongtaek.carbon.entity.StdgSoilCarbonId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface StdgSoilCarbonRepository
        extends JpaRepository<StdgSoilCarbon, StdgSoilCarbonId> {

    @Query("SELECT MAX(s.fbctnYr) FROM StdgSoilCarbon s")
    Short findMaxYear();

    /** 읍면동별 토양 탄소저장량 합산 (내림차순) */
    @Query("""
            SELECT s.stdgNm, SUM(s.soilCbnStrgat)
            FROM StdgSoilCarbon s
            WHERE s.fbctnYr = :year
            GROUP BY s.stdgCd, s.stdgNm
            ORDER BY SUM(s.soilCbnStrgat) DESC
            """)
    List<Object[]> sumSoilByStdg(@Param("year") Short year);

    /** 연도별 전체 토양 탄소저장량 합산 (모든 연도) */
    @Query("SELECT s.fbctnYr, SUM(s.soilCbnStrgat) FROM StdgSoilCarbon s GROUP BY s.fbctnYr ORDER BY s.fbctnYr ASC")
    List<Object[]> sumTotalStorageByAllYears();

    /** 전체 토양 탄소저장량 합산 */
    @Query("SELECT SUM(s.soilCbnStrgat) FROM StdgSoilCarbon s WHERE s.fbctnYr = :year")
    BigDecimal sumTotalStorageByYear(@Param("year") Short year);

    /** 전체 면적 합산 */
    @Query("SELECT SUM(s.biotopArea) FROM StdgSoilCarbon s WHERE s.fbctnYr = :year")
    BigDecimal sumTotalAreaByYear(@Param("year") Short year);

    /** 토지유형별 저장량 + 면적 합산 (내림차순) */
    @Query("""
            SELECT s.lclsfNm, SUM(s.soilCbnStrgat), SUM(s.biotopArea)
            FROM StdgSoilCarbon s
            WHERE s.fbctnYr = :year
            GROUP BY s.lclsfCd, s.lclsfNm
            ORDER BY SUM(s.soilCbnStrgat) DESC
            """)
    List<Object[]> sumSoilByLandType(@Param("year") Short year);
}