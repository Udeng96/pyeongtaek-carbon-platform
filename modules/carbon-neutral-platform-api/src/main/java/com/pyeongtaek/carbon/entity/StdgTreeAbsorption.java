package com.pyeongtaek.carbon.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "stdg_tree_absorption", schema = "carbon")
@IdClass(StdgTreeAbsorptionId.class)
@Getter
@NoArgsConstructor
public class StdgTreeAbsorption {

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

    /** 단위면적당 GPP (kgC/㎡/yr) */
    @Column(name = "sqmt1_gpp", precision = 18, scale = 9)
    private BigDecimal sqmt1Gpp;

    /** 단위면적당 NPP (kgC/㎡/yr) */
    @Column(name = "sqmt1_npp", precision = 18, scale = 9)
    private BigDecimal sqmt1Npp;

    /** 비오톱 전체 GPP (kgC/yr) */
    @Column(name = "biotop_whol_gpp", precision = 18, scale = 4)
    private BigDecimal biotopWholGpp;

    /** 비오톱 전체 NPP = 탄소흡수량 (kgC/yr) */
    @Column(name = "biotop_whol_npp", precision = 18, scale = 4)
    private BigDecimal biotopWholNpp;

    /** 비오톱 면적 (㎡) */
    @Column(name = "biotop_area", precision = 18, scale = 5)
    private BigDecimal biotopArea;
}