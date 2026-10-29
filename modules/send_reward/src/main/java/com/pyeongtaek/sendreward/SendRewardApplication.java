package com.pyeongtaek.sendreward;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SendRewardApplication {

    public static void main(String[] args) {
        SpringApplication.run(SendRewardApplication.class, args);
    }
}
