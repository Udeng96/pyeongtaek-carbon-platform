package com.pyeongtaek.carbon.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "stdg_soil_carbon", schema = "carbon")
@IdClass(StdgSoilCarbonId.class)
@Getter
@NoArgsConstructor
public class StdgSoilCarbon {

    @Id
    @Column(name = "fbctn_yr", nullable = false)
    private Short fbctnYr;

    @Id
    @Column(name = "stdg_cd", nullable = false, length = 20)
    private String stdgCd;

    @Id
    @Column(name = "lclsf_cd", nullable = false, length = 10)
    private String lclsfCd;

    @Column(name = "stdg_nm", nullable = false, length = 100)
    private String stdgNm;

    @Column(name = "lclsf_nm", nullable = false, length = 100)
    private String lclsfNm;

    /** 비오톱 면적 (㎡) */
    @Column(name = "biotop_area", precision = 18, scale = 5)
    private BigDecimal biotopArea;

    /** 토양 탄소저장량 (tC) */
    @Column(name = "soil_cbn_strgat", precision = 18, scale = 4)
    private BigDecimal soilCbnStrgat;
}