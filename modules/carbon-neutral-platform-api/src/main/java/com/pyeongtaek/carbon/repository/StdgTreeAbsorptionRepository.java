package com.pyeongtaek.carbon.repository;

import com.pyeongtaek.carbon.entity.StdgTreeAbsorption;
import com.pyeongtaek.carbon.entity.StdgTreeAbsorptionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface StdgTreeAbsorptionRepository
        extends JpaRepository<StdgTreeAbsorption, StdgTreeAbsorptionId> {

    @Query("SELECT MAX(t.fbctnYr) FROM StdgTreeAbsorption t")
    Short findMaxYear();

    /** 읍면동별 NPP 합산 (내림차순) */
    @Query("""
            SELECT t.stdgNm, SUM(t.biotopWholNpp)
            FROM StdgTreeAbsorption t
            WHERE t.fbctnYr = :year
            GROUP BY t.stdgCd, t.stdgNm
            ORDER BY SUM(t.biotopWholNpp) DESC
            """)
    List<Object[]> sumNppByStdg(@Param("year") Short year);

    /** 전체 NPP 합산 */
    @Query("SELECT SUM(t.biotopWholNpp) FROM StdgTreeAbsorption t WHERE t.fbctnYr = :year")
    BigDecimal sumTotalNppByYear(@Param("year") Short year);

    /** 산림(자연산림+식재산림) NPP 합산 */
    @Query("SELECT SUM(t.biotopWholNpp) FROM StdgTreeAbsorption t WHERE t.fbctnYr = :year AND t.lclsfNm IN ('자연산림', '식재산림')")
    BigDecimal sumForestNppByYear(@Param("year") Short year);

    /** 읍면동별 산림(자연산림+식재산림) NPP 합산 (내림차순) */
    @Query("""
            SELECT t.stdgNm, SUM(t.biotopWholNpp)
            FROM StdgTreeAbsorption t
            WHERE t.fbctnYr = :year AND t.lclsfNm IN ('자연산림', '식재산림')
            GROUP BY t.stdgCd, t.stdgNm
            ORDER BY SUM(t.biotopWholNpp) DESC
            """)
    List<Object[]> sumForestNppByStdg(@Param("year") Short year);

    /** 산림(자연산림+식재산림) 면적 합산 */
    @Query("SELECT SUM(t.biotopArea) FROM StdgTreeAbsorption t WHERE t.fbctnYr = :year AND t.lclsfNm IN ('자연산림', '식재산림')")
    BigDecimal sumForestAreaByYear(@Param("year") Short year);

    /** 토지유형별 NPP + 면적 합산 (내림차순) */
    @Query("""
            SELECT t.lclsfNm, SUM(t.biotopWholNpp), SUM(t.biotopArea)
            FROM StdgTreeAbsorption t
            WHERE t.fbctnYr = :year
            GROUP BY t.lclsfCd, t.lclsfNm
            ORDER BY SUM(t.biotopWholNpp) DESC
            """)
    List<Object[]> sumNppByLandType(@Param("year") Short year);
}