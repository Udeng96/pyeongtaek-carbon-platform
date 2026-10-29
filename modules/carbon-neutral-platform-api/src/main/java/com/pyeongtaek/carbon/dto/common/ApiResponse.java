package com.pyeongtaek.carbon.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;

@Getter
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ApiResponse<T> {

    private final String resultCode;
    private final String desc;
    private final T result;

    private ApiResponse(String resultCode, String desc, T result) {
        this.resultCode = resultCode;
        this.desc = desc;
        this.result = result;
    }

    public static <T> ApiResponse<T> success(T result) {
        return new ApiResponse<>("SUCCESS", null, result);
    }

    public static <T> ApiResponse<T> success() {
        return new ApiResponse<>("SUCCESS", null, null);
    }

    public static <T> ApiResponse<T> fail(String desc) {
        return new ApiResponse<>("FAIL", desc, null);
    }
}
