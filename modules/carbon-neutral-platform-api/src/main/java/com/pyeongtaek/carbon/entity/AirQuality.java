package com.pyeongtaek.carbon.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

@Getter
@Entity
@Table(name = "air_quality", schema = "weather")
public class AirQuality {

    @Id
    @Column(name = "air_quality_id")
    private String airQualityId;

    @Column(name = "station_name")
    private String stationName;

    /** 측정 시각 (yyyyMMddHHmm) */
    @Column(name = "data_time")
    private String dataTime;

    /** PM10 미세먼지 농도 */
    @Column(name = "pm10_value")
    private String pm10Value;

    /** PM2.5 초미세먼지 농도 */
    @Column(name = "pm25_value")
    private String pm25Value;
}