package com.pyeongtaek.carbon.entity;

import java.io.Serializable;
import java.util.Objects;

public class StdgSigunEmissionId implements Serializable {
    private String sigunNm;
    private Short  statYear;

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StdgSigunEmissionId that)) return false;
        return Objects.equals(sigunNm, that.sigunNm) && Objects.equals(statYear, that.statYear);
    }
    @Override public int hashCode() { return Objects.hash(sigunNm, statYear); }
}