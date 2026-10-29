package com.pyeongtaek.carbon.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "stdg_tree_absorption_total", schema = "carbon")
@IdClass(StdgTreeAbsorptionTotalId.class)
@Getter
@NoArgsConstructor
public class StdgTreeAbsorptionTotal {

    @Id
    @Column(name = "fbctn_yr", nullable = false)
    private Short fbctnYr;

    @Id
    @Column(name = "stdg_nm", nullable = false, length = 100)
    private String stdgNm;

    @Column(name = "natural_forest", precision = 18, scale = 4)
    private BigDecimal naturalForest;

    @Column(name = "planted_forest", precision = 18, scale = 4)
    private BigDecimal plantedForest;

    @Column(name = "mountain_wetland", precision = 18, scale = 4)
    private BigDecimal mountainWetland;

    @Column(name = "lake", precision = 18, scale = 4)
    private BigDecimal lake;

    @Column(name = "river_wetland", precision = 18, scale = 4)
    private BigDecimal riverWetland;

    @Column(name = "coastal_wetland", precision = 18, scale = 4)
    private BigDecimal coastalWetland;

    @Column(name = "agricultural", precision = 18, scale = 4)
    private BigDecimal agricultural;

    @Column(name = "green_space", precision = 18, scale = 4)
    private BigDecimal greenSpace;

    @Column(name = "urban", precision = 18, scale = 4)
    private BigDecimal urban;
}