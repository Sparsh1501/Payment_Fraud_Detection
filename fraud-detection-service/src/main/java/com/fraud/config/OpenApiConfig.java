package com.fraud.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI fraudOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Real-Time Payment Fraud Detection API")
                .description("Dashboard, fraud case management and pipeline simulation endpoints")
                .version("1.0.0")
                .contact(new Contact().name("Fraud Platform Team")));
    }
}
