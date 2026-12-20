package com.example.old.wc_bank_cms.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(CmsProperties.class)
public class CmsConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
