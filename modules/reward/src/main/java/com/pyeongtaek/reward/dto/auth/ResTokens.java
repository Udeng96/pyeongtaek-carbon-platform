package com.pyeongtaek.reward.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * IF-G6CP-G4-R001 송신(결과) Message 의 result 값.
 */
@Getter
@AllArgsConstructor
public class ResTokens {

    @JsonProperty("access_token")
    private final String accessToken;

    @JsonProperty("token_type")
    private final String tokenType;

    @JsonProperty("exp_time")
    private final String expTime;
}
