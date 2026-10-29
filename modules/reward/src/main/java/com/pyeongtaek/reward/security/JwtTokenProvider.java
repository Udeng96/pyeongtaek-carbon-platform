package com.pyeongtaek.reward.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

@Component
public class JwtTokenProvider {

    /** IF-G6CP-G4-R001 exp_time 포맷 (14자리). */
    private static final DateTimeFormatter EXP_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final SecretKey secretKey;
    private final long accessTokenExpiry;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.access-token-expiry}") long accessTokenExpiry) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenExpiry = accessTokenExpiry;
    }

    /**
     * access_token 은 명세상 128자 제한이라 길이를 최소로 유지한다.
     * - payload 는 sub, exp 만. iat 를 넣으면 초과한다.
     * - 알고리즘을 HS256 으로 고정한다. 생략하면 jjwt 가 키 길이에 맞춰 HS384/HS512 를 골라
     *   서명이 길어지면서 128자를 넘는다.
     */
    public String createAccessToken(String userId) {
        return Jwts.builder()
                .subject(userId)
                .expiration(new Date(System.currentTimeMillis() + accessTokenExpiry))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    public LocalDateTime getExpiresAt(String token) {
        Date expiration = parseClaims(token).getPayload().getExpiration();
        return LocalDateTime.ofInstant(expiration.toInstant(), ZoneId.systemDefault());
    }

    /** exp_time 응답값. */
    public String getExpireTime(String token) {
        return getExpiresAt(token).format(EXP_TIME_FORMAT);
    }

    /** 유효하지 않으면 JwtException 을 던진다. 사유별 처리는 호출측에서 한다. */
    public void verify(String token) {
        parseClaims(token);
    }

    public String getUserId(String token) {
        return parseClaims(token).getPayload().getSubject();
    }

    private Jws<Claims> parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token);
    }
}
