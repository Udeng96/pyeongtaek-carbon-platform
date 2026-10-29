package com.pyeongtaek.carbon.entity;

import lombok.EqualsAndHashCode;

import java.io.Serializable;

@EqualsAndHashCode
public class StdgSoilCarbonId implements Serializable {
    private Short  fbctnYr;
    private String stdgCd;
    private String lclsfCd;
}