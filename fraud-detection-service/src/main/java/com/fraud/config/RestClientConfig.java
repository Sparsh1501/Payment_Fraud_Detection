package com.fraud.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient mlRestClient(MlServiceProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // Keep timeouts tight so a slow ML service trips the fallback fast.
        factory.setConnectTimeout(Duration.ofMillis(Math.max(50, properties.getTimeoutMs())));
        factory.setReadTimeout(Duration.ofMillis(Math.max(50, properties.getTimeoutMs())));
        return RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(factory)
                .build();
    }
}
