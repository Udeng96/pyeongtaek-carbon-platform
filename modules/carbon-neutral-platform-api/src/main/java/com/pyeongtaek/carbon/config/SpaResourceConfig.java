package com.pyeongtaek.carbon.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

@Configuration
public class SpaResourceConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/terrain/**")
                .addResourceLocations("classpath:/static/carbon/terrain/")
                .resourceChain(true);

        registry.addResourceHandler("/carbon", "/carbon/**")
                .addResourceLocations("classpath:/static/carbon/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        if (resourcePath.isEmpty() || resourcePath.equals("/")) {
                            return location.createRelative("index.html");
                        }
                        Resource resource = location.createRelative(resourcePath);
                        if (resource.exists() && resource.isReadable()) {
                            return resource;
                        }
                        // 확장자가 있으면 정적 자산 요청 → 404 (index.html 폴백 금지)
                        if (resourcePath.contains(".")) {
                            return null;
                        }
                        // 확장자 없으면 SPA 클라이언트 라우트 → index.html
                        return location.createRelative("index.html");
                    }
                });
    }
}
