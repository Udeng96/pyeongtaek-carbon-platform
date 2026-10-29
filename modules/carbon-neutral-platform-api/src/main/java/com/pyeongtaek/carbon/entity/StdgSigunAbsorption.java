package com.pyeongtaek.carbon.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@Entity
@Table(name = "stdg_sigun_absorption")
public class StdgSigunAbsorption {

    @Id
    @Column(name = "sigun_nm", length = 20)
    private String sigunNm;

    /** 자연산림 (kgC/yr) */
    @Column(name = "natural_forest")
    private Long naturalForest;

    /** 식재산림 (kgC/yr) */
    @Column(name = "planted_forest")
    private Long plantedForest;

    /** 산지습지 (kgC/yr) */
    @Column(name = "mountain_wetland")
    private Long mountainWetland;

    /** 호소 (kgC/yr) */
    @Column(name = "lake")
    private Long lake;

    /** 하천습지 (kgC/yr) */
    @Column(name = "river_wetland")
    private Long riverWetland;

    /** 연안습지 (kgC/yr) */
    @Column(name = "coastal_wetland")
    private Long coastalWetland;

    /** 농업지역 (kgC/yr) */
    @Column(name = "agricultural")
    private Long agricultural;

    /** 조성녹지 (kgC/yr) */
    @Column(name = "green_space")
    private Long greenSpace;

    /** 시가화건조지 (kgC/yr) */
    @Column(name = "urban")
    private Long urban;

    /** 합계 (kgC/yr) */
    @Column(name = "total")
    private Long total;
}