package com.pyeongtaek.reward.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** 인증 실패 사유. 응답에는 담지 않고(resultCode 4 로 통일) 서버 로그와 수신 이력에만 남긴다. */
    public static final String ATTR_AUTH_FAIL_REASON = "authFailReason";

    /** 명세서 Authorization 헤더 예시의 "Mutual" 은 오기로 확인됨. Bearer 만 허용한다(대소문자 무관). */
    private static final String SCHEME = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;

    /** 발급 대상 계정. 서명이 맞아도 이 계정이 아니면 통과시키지 않는다. */
    private final String allowedUserId;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, String allowedUserId) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.allowedUserId = allowedUserId;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        authenticate(request);
        filterChain.doFilter(request, response);
    }

    private void authenticate(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (!StringUtils.hasText(header)) {
            request.setAttribute(ATTR_AUTH_FAIL_REASON, "Authorization 헤더 없음");
            return;
        }

        String token = resolveToken(header);
        if (token == null) {
            request.setAttribute(ATTR_AUTH_FAIL_REASON, "미지원 인증 스킴 : " + header.split(" ")[0]);
            return;
        }

        try {
            jwtTokenProvider.verify(token);
            String userId = jwtTokenProvider.getUserId(token);

            // 서명 검증만으로는 부족하다. 같은 서명키를 쓰는 다른 모듈의 토큰이 통과할 수 있으므로
            // 연계 계정으로 발급된 토큰인지까지 확인한다.
            if (!allowedUserId.equals(userId)) {
                fail(request, "허용되지 않은 계정 : " + userId);
                return;
            }

            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList()));
        } catch (ExpiredJwtException e) {
            fail(request, "토큰 만료 - 만료시각=" + e.getClaims().getExpiration());
        } catch (SignatureException e) {
            fail(request, "서명 불일치 - 우리가 발급한 토큰이 아님");
        } catch (MalformedJwtException e) {
            fail(request, "토큰 형식 오류 : " + e.getMessage());
        } catch (JwtException | IllegalArgumentException e) {
            fail(request, "토큰 검증 실패 : " + e.getMessage());
        }
    }

    private void fail(HttpServletRequest request, String reason) {
        request.setAttribute(ATTR_AUTH_FAIL_REASON, reason);
        log.warn("[Auth] {}", reason);
    }

    private String resolveToken(String header) {
        // 인증 스킴은 대소문자를 구분하지 않는다(RFC 7235). 응답의 token_type 이 "bearer" 라 그대로 쓰는 송신측도 통과시킨다.
        return header.regionMatches(true, 0, SCHEME, 0, SCHEME.length())
                ? header.substring(SCHEME.length()).trim() : null;
    }
}
