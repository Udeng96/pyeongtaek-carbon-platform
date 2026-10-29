package com.pyeongtaek.carbon.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@Getter
@Setter
@ConfigurationProperties(prefix = "vworld")
public class VWorldProperties {

    private String domain;
    private Map<String, ApiConfig> api;
    private Params params;

    @Getter
    @Setter
    public static class ApiConfig {
        private String url;
        private String service;
        private String request;
        private String type;
    }

    @Getter
    @Setter
    public static class Params {
        private String key;
        private String version;
        private String crs;
        private int size;
        private int page;
        private String format;
        private String errorformat;
    }
}
