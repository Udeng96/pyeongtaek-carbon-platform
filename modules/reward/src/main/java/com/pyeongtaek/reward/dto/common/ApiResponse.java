package com.pyeongtaek.reward.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pyeongtaek.reward.enums.ResultCode;
import lombok.Getter;

/**
 * G4 연계 인터페이스 공통 응답 (IF-G6CP-G4-R001 / R002 송신결과 Message).
 */
@Getter
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ApiResponse<T> {

    private final String resultCode;
    private final String desc;
    private final T result;

    private ApiResponse(ResultCode resultCode, T result) {
        this.resultCode = resultCode.getCode();
        this.desc = resultCode.getDesc();
        this.result = result;
    }

    public static <T> ApiResponse<T> success(T result) {
        return new ApiResponse<>(ResultCode.SUCCESS, result);
    }

    public static <T> ApiResponse<T> success() {
        return success(null);
    }

    public static <T> ApiResponse<T> outcome(ResultCode code, T result) {
        return new ApiResponse<>(code, result);
    }

    public static <T> ApiResponse<T> fail(ResultCode resultCode) {
        return new ApiResponse<>(resultCode, null);
    }
}
