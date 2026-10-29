package com.pyeongtaek.reward.utils;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RequestUtilsTest {
    @ParameterizedTest
    @ValueSource(strings = {",", ", ,", "", "invalid-forwarded-address-that-exceeds-forty-five-characters"})
    void malformedHeaderFallsBackToConnectionAddress(String forwarded) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-For", forwarded);
        assertEquals("127.0.0.1", RequestUtils.clientIp(request));
    }

    @Test void firstProxyAddressIsPreserved() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "2001:db8::1, 192.0.2.234");
        assertEquals("2001:db8::1", RequestUtils.clientIp(request));
    }
}
