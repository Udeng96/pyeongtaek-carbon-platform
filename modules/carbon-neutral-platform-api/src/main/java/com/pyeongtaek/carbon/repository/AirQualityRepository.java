package com.pyeongtaek.carbon.repository;

import com.pyeongtaek.carbon.entity.AirQuality;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AirQualityRepository extends JpaRepository<AirQuality, String> {

    @Query("""
            SELECT a FROM AirQuality a
            WHERE a.stationName = :stationName
            AND a.pm10Value <> '-' AND a.pm25Value <> '-'
            ORDER BY a.dataTime DESC
            """)
    List<AirQuality> findLatest(@Param("stationName") String stationName, Pageable pageable);
}