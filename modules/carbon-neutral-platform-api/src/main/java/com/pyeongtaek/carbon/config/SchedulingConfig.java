package com.pyeongtaek.carbon.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.preview.read-only", havingValue = "false", matchIfMissing = true)
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
