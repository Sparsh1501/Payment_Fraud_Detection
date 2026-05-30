package com.fraud.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.util.Map;

/**
 * Declarative topic creation. Spring's KafkaAdmin provisions these at startup.
 */
@Configuration
public class KafkaTopicConfig {

    public static final String PAYMENT_EVENTS = "payment.events";
    public static final String FRAUD_DECISIONS = "fraud.decisions";
    public static final String FRAUD_ALERTS = "fraud.alerts";
    public static final String PAYMENT_EVENTS_DLQ = "payment.events.dlq";

    private static final String SEVEN_DAYS_MS = String.valueOf(7L * 24 * 60 * 60 * 1000);

    @Bean
    public NewTopic paymentEventsTopic() {
        return TopicBuilder.name(PAYMENT_EVENTS)
                .partitions(12)
                .replicas(1)
                .configs(Map.of("retention.ms", SEVEN_DAYS_MS))
                .build();
    }

    @Bean
    public NewTopic fraudDecisionsTopic() {
        return TopicBuilder.name(FRAUD_DECISIONS)
                .partitions(12)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic fraudAlertsTopic() {
        return TopicBuilder.name(FRAUD_ALERTS)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic paymentEventsDlqTopic() {
        return TopicBuilder.name(PAYMENT_EVENTS_DLQ)
                .partitions(3)
                .replicas(1)
                .configs(Map.of("retention.ms", SEVEN_DAYS_MS))
                .build();
    }
}
