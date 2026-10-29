package com.pyeongtaek.carbon.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "stdg_carbon_emission", schema = "carbon")
@IdClass(StdgCarbonEmissionId.class)
@Getter
@NoArgsConstructor
public class StdgCarbonEmission {

    @Id
    @Column(name = "cmpttn_yr", nullable = false)
    private Short cmpttnYr;

    @Id
    @Column(name = "stdg_cd", nullable = false, length = 20)
    private String stdgCd;

    @Column(name = "stdg_nm", nullable = false, length = 100)
    private String stdgNm;

    /** 건물 전기 탄소배출량 (tCO₂eq) */
    @Column(name = "bldg_elpwr_use_cbn_ehqty", precision = 15, scale = 4)
    private BigDecimal bldgElpwrUseCbnEhqty;

    /** 건물 가스 탄소배출량 (tCO₂eq) */
    @Column(name = "bldg_gas_use_cbn_ehqty", precision = 15, scale = 4)
    private BigDecimal bldgGasUseCbnEhqty;

    /** 건물 난방 탄소배출량 (tCO₂eq) */
    @Column(name = "bldg_hetng_use_cbn_ehqty", precision = 15, scale = 4)
    private BigDecimal bldgHetngUseCbnEhqty;

    /** 교통 탄소배출량 (tCO₂eq) */
    @Column(name = "trsp_lv6_cbn_ehqty", precision = 15, scale = 4)
    private BigDecimal trspLv6CbnEhqty;

    /** 총합계 탄소배출량 (tCO₂eq) */
    @Column(name = "sum_ehqty", precision = 15, scale = 4)
    private BigDecimal sumEhqty;
}