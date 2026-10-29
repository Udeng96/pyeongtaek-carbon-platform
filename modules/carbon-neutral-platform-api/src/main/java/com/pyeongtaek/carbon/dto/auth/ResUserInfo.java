package com.pyeongtaek.carbon.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ResUserInfo {

    private final String id;
    private final String email;
    private final String name;

    @JsonProperty("use_yn")
    private final String useYn;

    @JsonProperty("user_company")
    private final String userCompany;
}
