package com.pyeongtaek.carbon.config;

import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Restrict the local production-data preview to read requests. */
@Configuration
@ConditionalOnProperty(name = "app.preview.read-only", havingValue = "true")
public class ReadOnlyPreviewConfig {
    @Bean
    public FilterRegistrationBean<jakarta.servlet.Filter> previewReadOnlyFilter() {
        var registration = new FilterRegistrationBean<jakarta.servlet.Filter>();
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.setFilter((request, response, chain) -> {
            var http = (HttpServletRequest) request;
            // 로그인은 토큰만 발급하며 DB에 쓰지 않는다. 시설 조회 클라이언트가 사용한다.
            boolean tokenLogin = "POST".equals(http.getMethod())
                    && "/api/auth/v1/login".equals(http.getRequestURI());
            if (!tokenLogin && !Set.of("GET", "HEAD", "OPTIONS").contains(http.getMethod())) {
                ((HttpServletResponse) response).sendError(403, "Read-only preview");
                return;
            }
            chain.doFilter(request, response);
        });
        return registration;
    }
}
