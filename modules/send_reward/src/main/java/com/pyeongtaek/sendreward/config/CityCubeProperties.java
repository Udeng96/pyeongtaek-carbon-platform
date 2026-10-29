package com.pyeongtaek.sendreward.config;

import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * CityCube 개방 API 연동 설정 (연동가이드 v2.0).
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "citycube")
public class CityCubeProperties {

    /** 인증서버주소 - 토큰 발급 전용. 업무 API 주소와 다르다. */
    @NotBlank
    private String authUrl;

    /** 플랫폼주소 - 업무 API. */
    @NotBlank
    private String apiUrl;

    /** 명세 고정값 public-example-adf72c5aed6a. */
    @NotBlank
    private String clientId;

    /** Basic 헤더 생성에 쓴다. 담당자 안내값. */
    @NotBlank
    private String clientSecret;

    /** 명세 고정값 ROLE_EXSERVICE. */
    @NotBlank
    private String scope;

    @NotBlank
    private String username;
    @NotBlank
    private String password;

    /** 지자체 코드. 평택 gyept. */
    @NotBlank
    private String tenantCd;

    /**
     * 서비스 코드. 비워두면 리워드의 lnk_tgt(G1~G4) 를 그대로 쓴다.
     * 데이터얼라이언스가 평택에 단일 코드를 발급하면 여기에 채워 덮어쓴다.
     */
    private String serviceCd;
}
