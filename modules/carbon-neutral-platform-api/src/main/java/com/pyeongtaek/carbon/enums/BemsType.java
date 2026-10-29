package com.pyeongtaek.carbon.enums;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum BemsType {
    HEATING("heating"),
    ELECHOT("elechot"),
    COLD("cold"),
    WATER("water"),
    GAS("gas"),
    ELECTRIC("electric");

    private final String code;

    BemsType(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static final Set<String> CODES = Arrays.stream(values())
            .map(BemsType::getCode)
            .collect(Collectors.toUnmodifiableSet());
}
