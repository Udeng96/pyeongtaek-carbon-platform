package com.pyeongtaek.carbon.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class ReqRefreshToken {

    @NotBlank
    private String refresh_token;
}
