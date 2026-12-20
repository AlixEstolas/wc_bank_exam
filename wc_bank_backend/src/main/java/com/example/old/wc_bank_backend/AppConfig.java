package com.example.old.wc_bank_backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
@EnableResilientMethods
public class AppConfig {

    @Bean
    public RestClient restClient(@Value("${app.cms.base-url:http://localhost:8067}") String cmsBaseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(4));

        return RestClient.builder()
                .baseUrl(cmsBaseUrl)
                .requestFactory(factory)
                .build();
    }

}
