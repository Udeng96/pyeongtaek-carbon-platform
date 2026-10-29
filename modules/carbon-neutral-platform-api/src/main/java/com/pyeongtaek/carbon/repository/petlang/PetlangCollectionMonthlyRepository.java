package com.pyeongtaek.carbon.repository.petlang;

import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionMonthly;
import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionMonthlyId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PetlangCollectionMonthlyRepository
        extends JpaRepository<PetlangCollectionMonthly, PetlangCollectionMonthlyId> {

    List<PetlangCollectionMonthly> findByCollectionYearMonthBetween(String from, String to);

    List<PetlangCollectionMonthly> findByMachineCodeInAndCollectionYearMonthBetween(
            List<String> machineCodes, String from, String to);

    @Query(value = """
        SELECT coalesce(sum(total_quantity),0) AS quantity,
               coalesce(sum(total_weight),0) AS weight_g,
               sum(carbon_reduction_tco2eq) AS carbon_reduction_tco2eq,
               max(synced_at) AS last_synced_at, count(*) AS records,
               max(collection_year_month) AS last_month
        FROM g4.petlang_collection_monthly
        WHERE collection_year_month BETWEEN :from AND :to
        """, nativeQuery = true)
    Map<String, Object> totals(@Param("from") String from, @Param("to") String to);

    @Query(value = """
        SELECT machine_code, collection_year_month AS ym,
               total_quantity AS quantity, total_weight AS weight_g, carbon_reduction_tco2eq
        FROM g4.petlang_collection_monthly
        WHERE collection_year_month BETWEEN :from AND :to AND machine_code IN (:codes)
        ORDER BY machine_code, collection_year_month
        """, nativeQuery = true)
    List<Map<String, Object>> monthlyTotalsByMachine(@Param("codes") List<String> codes,
            @Param("from") String from, @Param("to") String to);
}
