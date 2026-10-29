package com.pyeongtaek.sendreward.dto.citycube;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;

/**
 * CityCube 표준 오류 응답 바디.
 * code 는 406 포인트 정책 세부코드(10000~10006) 또는 외부 연동 오류 코드가 담긴다.
 */
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ResApiError {

    private String path;
    private String code;
    private String message;
    private String error;
    private Integer status;
}
