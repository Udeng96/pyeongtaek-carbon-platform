package com.pyeongtaek.carbon.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class ReqLogin {

    @NotBlank
    private String user_id;

    @NotBlank
    private String user_pw;
}
