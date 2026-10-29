package com.pyeongtaek.carbon.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

@Getter
@Entity
@Table(name = "ultra_srt_fcst", schema = "weather")
public class UltraSrtFcst {

    @Id
    @Column(name = "ultra_srt_fcst_id")
    private String ultraSrtFcstId;

    @Column(name = "base_date")
    private String baseDate;

    @Column(name = "base_time")
    private String baseTime;

    @Column(name = "fcst_date")
    private String fcstDate;

    @Column(name = "fcst_time")
    private String fcstTime;

    @Column(name = "nx")
    private Integer nx;

    @Column(name = "ny")
    private Integer ny;

    /** 기온 (°C) */
    @Column(name = "t1h")
    private String t1h;

    /** 하늘상태 (1:맑음, 3:구름많음, 4:흐림) */
    @Column(name = "sky")
    private String sky;

    /** 강수형태 (0:없음, 1:비, 2:비/눈, 3:눈, 4:소나기) */
    @Column(name = "pty")
    private String pty;
}