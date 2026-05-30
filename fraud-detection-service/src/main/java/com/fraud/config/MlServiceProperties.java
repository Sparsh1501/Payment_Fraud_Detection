package com.fraud.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "ml-service")
public class MlServiceProperties {
    private String baseUrl = "http://localhost:8001";
    private long timeoutMs = 40;
    private int circuitBreakerThreshold = 5;
}
