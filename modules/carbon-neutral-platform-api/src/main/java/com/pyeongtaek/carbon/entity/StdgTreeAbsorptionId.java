package com.pyeongtaek.carbon.entity;

import lombok.EqualsAndHashCode;

import java.io.Serializable;

@EqualsAndHashCode
public class StdgTreeAbsorptionId implements Serializable {
    private Short  fbctnYr;
    private String stdgCd;
    private String lclsfCd;
}