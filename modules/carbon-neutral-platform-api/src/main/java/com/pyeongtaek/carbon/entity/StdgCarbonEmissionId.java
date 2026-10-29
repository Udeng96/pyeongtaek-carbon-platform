package com.pyeongtaek.carbon.entity;

import lombok.EqualsAndHashCode;

import java.io.Serializable;

@EqualsAndHashCode
public class StdgCarbonEmissionId implements Serializable {
    private Short  cmpttnYr;
    private String stdgCd;
}