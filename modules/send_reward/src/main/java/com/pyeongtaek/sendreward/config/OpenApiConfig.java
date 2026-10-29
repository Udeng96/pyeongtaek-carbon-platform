package com.pyeongtaek.sendreward.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("평택 탄소중립플랫폼 리워드 송신 배치")
                        .description("reward 스키마에 수신된 리워드를 CityCube(G5) 포인트로 적립하는 배치 모듈입니다.")
                        .version("v1.0"));
    }
}
