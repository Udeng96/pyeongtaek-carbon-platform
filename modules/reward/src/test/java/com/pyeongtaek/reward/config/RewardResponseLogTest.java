package com.pyeongtaek.reward.config;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class RewardResponseLogTest {
    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "2", "4", "8", "9"})
    void logsFinalBodyAndPreservesResponseIncludingEarlyRejection(String code) throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(RewardRequestCacheFilter.class);
        var appender = new ListAppender<ILoggingEvent>();
        appender.start(); logger.addAppender(appender);
        try {
            var request = new MockHttpServletRequest("POST", "/api/G6/rewardData");
            request.setContent("{\"rewId\":\"2573\",\"lnkTgt\":\"G4\"}".getBytes(StandardCharsets.UTF_8));
            var response = new MockHttpServletResponse();
            String body = "{\"resultCode\":\"" + code + "\",\"desc\":\"응답\",\"result\":null}";
            new RewardRequestCacheFilter().doFilter(request, response, (req, res) -> {
                // 인증 필터가 본문을 읽기 전에 반려하는 경우도 응답을 보존해야 한다.
                if (!code.equals("4")) req.getInputStream().readAllBytes();
                res.setContentType("application/json");
                res.setCharacterEncoding("UTF-8");
                res.getWriter().write(body);
            });
            assertEquals(200, response.getStatus());
            assertEquals(body, response.getContentAsString());
            assertEquals(1, appender.list.size());
            String logged = appender.list.get(0).getFormattedMessage();
            assertTrue(logged.contains("[RewardResponse]"));
            assertTrue(logged.contains("body=" + body));
            if (!code.equals("4")) assertTrue(logged.contains("rewId=\"2573\""));
        } finally { logger.detachAppender(appender); appender.stop(); }
    }

    @Test void tokenResponseIsNotLogged() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(RewardRequestCacheFilter.class);
        var appender = new ListAppender<ILoggingEvent>();
        appender.start(); logger.addAppender(appender);
        try {
            var request = new MockHttpServletRequest("POST", "/api/G6/auth/login");
            var response = new MockHttpServletResponse();
            String body = "{\"access_token\":\"private-token\"}";
            new RewardRequestCacheFilter().doFilter(request, response,
                    (req, res) -> res.getWriter().write(body));
            assertEquals(body, response.getContentAsString());
            assertTrue(appender.list.isEmpty());
        } finally { logger.detachAppender(appender); appender.stop(); }
    }
}
