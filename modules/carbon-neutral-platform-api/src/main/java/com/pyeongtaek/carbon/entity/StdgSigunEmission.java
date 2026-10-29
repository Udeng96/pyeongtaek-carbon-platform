package com.pyeongtaek.carbon.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@Entity
@Table(name = "stdg_sigun_emission")
@IdClass(StdgSigunEmissionId.class)
public class StdgSigunEmission {

    @Id
    @Column(name = "sigun_nm", length = 20)
    private String sigunNm;

    @Id
    @Column(name = "stat_year")
    private Short statYear;

    /** 탄소배출 합계 (tCO₂eq) */
    @Column(name = "total")
    private Long total;

    /** 건물 전력 탄소 배출량 (tCO₂eq) */
    @Column(name = "elec")
    private Long elec;

    /** 건물 가스 탄소 배출량 (tCO₂eq) — 일부 연도 NULL */
    @Column(name = "gas")
    private Long gas;

    /** 건물 지역난방 탄소 배출량 (tCO₂eq) — 일부 시군 NULL */
    @Column(name = "heating")
    private Long heating;

    /** 수송 탄소 배출량 (tCO₂eq) — 2019년부터 존재 */
    @Column(name = "transport")
    private Long transport;
}