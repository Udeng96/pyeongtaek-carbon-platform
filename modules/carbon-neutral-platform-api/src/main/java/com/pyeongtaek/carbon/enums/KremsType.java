package com.pyeongtaek.carbon.enums;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum KremsType {
    WIND("wind"),
    FC("fc"),
    GEO("geo"),
    PV("pv");

    private final String code;

    KremsType(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static final Set<String> CODES = Arrays.stream(values())
            .map(KremsType::getCode)
            .collect(Collectors.toUnmodifiableSet());
}
