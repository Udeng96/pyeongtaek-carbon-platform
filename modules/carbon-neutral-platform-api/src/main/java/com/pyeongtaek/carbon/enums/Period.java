package com.pyeongtaek.carbon.enums;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum Period {
    HO("ho"),
    DA("da"),
    MO("mo");

    private final String code;

    Period(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static final Set<String> CODES = Arrays.stream(values())
            .map(Period::getCode)
            .collect(Collectors.toUnmodifiableSet());
}
