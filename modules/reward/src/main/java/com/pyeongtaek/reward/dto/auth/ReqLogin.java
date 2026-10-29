package com.pyeongtaek.reward.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

/**
 * IF-G6CP-G4-R001 송신(요청) Message Body. 명세 필드명을 그대로 노출한다.
 */
@Getter
public class ReqLogin {

    @NotBlank
    @Size(max = 10)
    private String user_id;

    @NotBlank
    @Size(max = 10)
    private String user_pw;
}
