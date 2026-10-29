package com.pyeongtaek.sendreward.dto.citycube;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

/**
 * POST [인증서버주소]/oauth/token 응답.
 */
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ResToken {

    @JsonProperty("access_token")
    private String accessToken;

    @JsonProperty("token_type")
    private String tokenType;

    /** 만료까지 남은 초. 명세 예시는 43199 지만 실제 응답은 훨씬 길다. 값을 그대로 쓴다. */
    @JsonProperty("expires_in")
    private long expiresIn;

    private String scope;
}
