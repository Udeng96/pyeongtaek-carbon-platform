package com.pyeongtaek.sendreward.dto.citycube;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;

/**
 * 포인트 적립 성공 응답. txId 는 적립 취소 등 사후 처리에 쓴다.
 */
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ResPointEarn {

    private Long txId;
}
