package com.pyeongtaek.reward.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.enums.ResultCode;
import com.pyeongtaek.reward.security.JwtAuthenticationFilter;
import com.pyeongtaek.reward.security.JwtTokenProvider;
import com.pyeongtaek.reward.service.RewardService;
import com.pyeongtaek.reward.utils.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Slf4j
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** 이 경로의 인증 실패만 수신 이력에 남긴다. 그 외 경로는 G4 와 무관한 호출이라 서버 로그로만 남긴다. */
    private static final String LINK_API_PREFIX = "/api/G6/";

    @Value("${reward.client.user-id}")
    private String clientUserId;

    private final JwtTokenProvider jwtTokenProvider;
    private final ObjectMapper objectMapper;

    @Lazy
    private final RewardService rewardService;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // IF-G6CP-G4-R001 토큰 발급 - 인증 불필요
                        .requestMatchers(HttpMethod.POST, "/api/G6/auth/login").permitAll()
                        // 적립 코드 조회 - 인증 불필요
                        .requestMatchers(HttpMethod.GET, "/api/G6/rewardCode").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // 그 외 (IF-G6CP-G4-R002 리워드 수신 등) 토큰 필요
                        .anyRequest().authenticated()
                )
                // 인증 실패도 G4 가 읽을 수 있게 resultCode 형식으로 응답한다
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeUnauthorized(req, res))
                        .accessDeniedHandler((req, res, e) -> writeUnauthorized(req, res))
                )
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider, clientUserId),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String uri = request.getRequestURI();
        String clientIp = RequestUtils.clientIp(request);
        String reason = (String) request.getAttribute(JwtAuthenticationFilter.ATTR_AUTH_FAIL_REASON);
        if (reason == null) {
            reason = "인증 정보 없음";
        }

        log.warn("[Auth] 인증 실패 - uri={}, ip={}, 사유={}", uri, clientIp, reason);

        if (uri.startsWith(LINK_API_PREFIX)) {
            try {
                rewardService.saveAuthFailLog(readBody(request), clientIp, reason);
            } catch (Exception e) {
                // DB 장애가 인증 실패 응답까지 가로막지 않도록 한다.
                log.error("[Auth] 인증 실패 이력 저장 실패 - uri={}", uri, e);
            }
        }

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(ResultCode.UNAUTHORIZED));
    }

    /** 컨트롤러가 실행되기 전이라 본문이 아직 읽히지 않은 상태다. */
    private String readBody(HttpServletRequest request) {
        try {
            String body = StreamUtils.copyToString(request.getInputStream(), StandardCharsets.UTF_8);
            return StringUtils.hasText(body) ? body : "(본문 없음)";
        } catch (IOException e) {
            return "(본문 읽기 실패)";
        }
    }
}
