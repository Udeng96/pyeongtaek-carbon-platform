package com.pyeongtaek.carbon.repository;

import com.pyeongtaek.carbon.entity.StdgTreeAbsorptionTotal;
import com.pyeongtaek.carbon.entity.StdgTreeAbsorptionTotalId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface StdgTreeAbsorptionTotalRepository
        extends JpaRepository<StdgTreeAbsorptionTotal, StdgTreeAbsorptionTotalId> {

    @Query(value = "SELECT MAX(fbctn_yr) FROM carbon.stdg_tree_absorption_total", nativeQuery = true)
    Short findMaxYear();

    /** 읍면동별 전체 NPP 합산 (내림차순) */
    @Query(value = """
            SELECT stdg_nm,
                   COALESCE(natural_forest,   0) + COALESCE(planted_forest,  0) +
                   COALESCE(mountain_wetland, 0) + COALESCE(lake,            0) +
                   COALESCE(river_wetland,    0) + COALESCE(coastal_wetland, 0) +
                   COALESCE(agricultural,     0) + COALESCE(green_space,     0) +
                   COALESCE(urban,            0) AS total
            FROM carbon.stdg_tree_absorption_total
            WHERE fbctn_yr = :year
            ORDER BY total DESC
            """, nativeQuery = true)
    List<Object[]> sumNppByStdg(@Param("year") Short year);

    /** 연도별 전체 NPP 합산 (모든 연도) */
    @Query(value = """
            SELECT fbctn_yr,
                   SUM(
                       COALESCE(natural_forest,   0) + COALESCE(planted_forest,  0) +
                       COALESCE(mountain_wetland, 0) + COALESCE(lake,            0) +
                       COALESCE(river_wetland,    0) + COALESCE(coastal_wetland, 0) +
                       COALESCE(agricultural,     0) + COALESCE(green_space,     0) +
                       COALESCE(urban,            0)
                   )
            FROM carbon.stdg_tree_absorption_total
            GROUP BY fbctn_yr
            ORDER BY fbctn_yr ASC
            """, nativeQuery = true)
    List<Object[]> sumTotalNppByAllYears();

    /** 전체 NPP 합산 */
    @Query(value = """
            SELECT SUM(
                COALESCE(natural_forest,   0) + COALESCE(planted_forest,  0) +
                COALESCE(mountain_wetland, 0) + COALESCE(lake,            0) +
                COALESCE(river_wetland,    0) + COALESCE(coastal_wetland, 0) +
                COALESCE(agricultural,     0) + COALESCE(green_space,     0) +
                COALESCE(urban,            0)
            )
            FROM carbon.stdg_tree_absorption_total
            WHERE fbctn_yr = :year
            """, nativeQuery = true)
    BigDecimal sumTotalNppByYear(@Param("year") Short year);
}