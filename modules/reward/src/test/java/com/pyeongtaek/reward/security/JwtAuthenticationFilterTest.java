package com.pyeongtaek.reward.security;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;

class JwtAuthenticationFilterTest {
    JwtTokenProvider provider = new JwtTokenProvider("test-secret-key-must-be-at-least-256-bits-long-0000", 60_000);
    JwtAuthenticationFilter filter = new JwtAuthenticationFilter(provider, "public-example-414e93bd0108");
    String token = provider.createAccessToken("public-example-414e93bd0108");

    @BeforeEach @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    MockHttpServletRequest call(String authorization) throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/G6/rewardData");
        request.addHeader("Authorization", authorization);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        return request;
    }

    @ParameterizedTest @ValueSource(strings = {"Bearer", "bearer", "BEARER"})
    void bearerSchemeIsCaseInsensitive(String scheme) throws Exception {
        var request = call(scheme + " " + token);
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(request.getAttribute(JwtAuthenticationFilter.ATTR_AUTH_FAIL_REASON));
    }

    @ParameterizedTest @ValueSource(strings = {"Mutual", "Basic"})
    void otherSchemesAreRejected(String scheme) throws Exception {
        var request = call(scheme + " " + token);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("미지원 인증 스킴 : " + scheme, request.getAttribute(JwtAuthenticationFilter.ATTR_AUTH_FAIL_REASON));
    }
}
