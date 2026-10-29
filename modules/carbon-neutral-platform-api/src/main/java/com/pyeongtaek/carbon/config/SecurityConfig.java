package com.pyeongtaek.carbon.config;

import com.pyeongtaek.carbon.security.JwtAuthenticationFilter;
import com.pyeongtaek.carbon.security.JwtTokenProvider;
import com.pyeongtaek.carbon.security.TokenCache;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenCache tokenCache;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 인증 없이 허용: 로그인
                        .requestMatchers(HttpMethod.POST, "/api/auth/v1/login").permitAll()
                        // 기존 carbon 플랫폼 엔드포인트 - 인증 불필요
                        .requestMatchers("/api/carbon/**").permitAll()
                        .requestMatchers("/api/g1building/**").permitAll()
                        .requestMatchers("/api/search/**").permitAll()
                        .requestMatchers("/api/stats/**").permitAll()
                        .requestMatchers("/api/weather/**").permitAll()
                        .requestMatchers("/api/petlang/**").permitAll()
                        .requestMatchers("/api/g3/**").permitAll()
                        // 프록시 엔드포인트
                        .requestMatchers("/vworld-wmts/**", "/gcs/**", "/ols/**").permitAll()
                        // 공통
                        .requestMatchers("/heartbeat").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // 그 외 (BEMS, KREMS, auth/me 등) 인증 필요
                        .anyRequest().authenticated()
                )
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider, tokenCache),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
