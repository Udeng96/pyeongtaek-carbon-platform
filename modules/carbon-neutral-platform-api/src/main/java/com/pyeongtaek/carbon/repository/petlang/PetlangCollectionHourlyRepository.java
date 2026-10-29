package com.pyeongtaek.carbon.repository.petlang;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** The provider returns daily cumulative totals, never hourly increments. */
@Repository
@RequiredArgsConstructor
public class PetlangCollectionHourlyRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public record Snapshot(String machineCode, long quantity, long weightG) {}

    @Transactional
    public void saveSnapshots(List<Snapshot> snapshots, LocalDateTime observedAt) {
        var params = snapshots.stream().map(s -> new MapSqlParameterSource(Map.<String, Object>of(
                "code", s.machineCode(), "date", observedAt.toLocalDate(),
                "hour", observedAt.getHour(), "quantity", s.quantity(),
                "weight", s.weightG(), "synced", observedAt))).toArray(MapSqlParameterSource[]::new);
        if (params.length == 0) return;
        jdbc.batchUpdate("""
                INSERT INTO g4.petlang_collection_hourly
                  (machine_code, collection_date, collection_hour, total_quantity, total_weight, synced_at)
                VALUES (:code, :date, :hour, :quantity, :weight, :synced)
                ON CONFLICT (machine_code, collection_date, collection_hour) DO UPDATE SET
                  total_quantity = EXCLUDED.total_quantity, total_weight = EXCLUDED.total_weight,
                  synced_at = EXCLUDED.synced_at
                WHERE EXCLUDED.synced_at >= petlang_collection_hourly.synced_at
                """, params);
    }

    public static final String TOTALS_SQL = """
            WITH samples AS (
                SELECT machine_code, collection_date, total_quantity, total_weight, carbon_reduction_tco2eq, synced_at, 0 AS priority
                FROM g4.petlang_collection_daily WHERE collection_date BETWEEN :from AND :to
                UNION ALL
                SELECT machine_code, collection_date, total_quantity, total_weight, carbon_reduction_tco2eq, synced_at, 1 AS priority
                FROM g4.petlang_collection_hourly WHERE collection_date BETWEEN :from AND :to
            ), ranked AS (
                SELECT *, row_number() OVER (
                  PARTITION BY machine_code, collection_date ORDER BY synced_at DESC NULLS LAST, priority DESC
                ) AS rank FROM samples
            )
            SELECT COALESCE(SUM(total_quantity), 0) AS quantity,
                   COALESCE(SUM(total_weight), 0) AS weight_g,
                   SUM(carbon_reduction_tco2eq) AS carbon_reduction_tco2eq,
                   MAX(synced_at) AS last_synced_at, COUNT(*) AS records
            FROM ranked WHERE rank = 1
            """;

    @Transactional(readOnly = true)
    public Map<String, Object> totals(LocalDate from, LocalDate to) {
        return jdbc.queryForMap(TOTALS_SQL, Map.of("from", from, "to", to));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> totalsForMachine(String machineCode, LocalDate from, LocalDate to) {
        return jdbc.queryForMap(TOTALS_SQL + " AND machine_code = :machineCode",
                Map.of("machineCode", machineCode, "from", from, "to", to));
    }

    /** 장비·월별 합계 — 홈 올해 합계(totals)와 같은 원본(일별 + 오늘 시간별 최신 스냅샷)을 월로 나눈 것. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> monthlyTotalsByMachine(List<String> machineCodes, LocalDate from, LocalDate to) {
        return jdbc.queryForList("""
                WITH samples AS (
                    SELECT machine_code, collection_date, total_quantity, total_weight, carbon_reduction_tco2eq, synced_at, 0 AS priority
                    FROM g4.petlang_collection_daily WHERE collection_date BETWEEN :from AND :to AND machine_code IN (:codes)
                    UNION ALL
                    SELECT machine_code, collection_date, total_quantity, total_weight, carbon_reduction_tco2eq, synced_at, 1 AS priority
                    FROM g4.petlang_collection_hourly WHERE collection_date BETWEEN :from AND :to AND machine_code IN (:codes)
                ), ranked AS (
                    SELECT *, row_number() OVER (
                      PARTITION BY machine_code, collection_date ORDER BY synced_at DESC NULLS LAST, priority DESC
                    ) AS rank FROM samples
                )
                SELECT machine_code, to_char(collection_date, 'YYYYMM') AS ym,
                       SUM(total_quantity) AS quantity, SUM(total_weight) AS weight_g,
                       SUM(carbon_reduction_tco2eq) AS carbon_reduction_tco2eq
                FROM ranked WHERE rank = 1
                GROUP BY machine_code, to_char(collection_date, 'YYYYMM') ORDER BY machine_code, ym
                """, Map.of("codes", machineCodes, "from", from, "to", to));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByDate(LocalDate date) {
        return jdbc.queryForList("""
                SELECT machine_code AS "machineCode", collection_date AS "collectionDate",
                       collection_hour AS "collectionHour", total_quantity AS "totalQuantity",
                       total_weight AS "totalWeightG", synced_at AS "syncedAt"
                FROM g4.petlang_collection_hourly WHERE collection_date = :date
                ORDER BY collection_hour, machine_code
                """, Map.of("date", date));
    }
}
