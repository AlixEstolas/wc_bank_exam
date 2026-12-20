package com.example.old.wc_bank_cms;


import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.lang.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AppConfig {

    @Bean
    public MongoClient mongoClient (){
        return MongoClients.create("mongodb://localhost:27017/local");
    }


    @Bean
    public WebMvcConfigurer corsConfigurer(){
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(@NonNull CorsRegistry registry) {
                WebMvcConfigurer.super.addCorsMappings(registry);

                registry.addMapping("/cards/**")
                        .allowedOrigins("http://localhost:8089")
                        .allowedMethods("GET", "POST", "PUT", "DELETE");
            }
        };
    }

}
