package com.fraud.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraud.config.KafkaTopicConfig;
import com.fraud.dto.FraudDecisionEvent;
import lombok.extern.slf4j.Slf4j;
import net.logstash.logback.argument.StructuredArguments;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Consumes the alert topic and emits structured logs for blocked transactions.
 * REVIEW cases are persisted by the orchestrator already, so this listener is
 * informational + audit log.
 */
@Slf4j
@Component
public class AlertConsumer {

    private final ObjectMapper mapper;

    public AlertConsumer(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @KafkaListener(
            topics = KafkaTopicConfig.FRAUD_ALERTS,
            groupId = "fraud-alerts-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onAlert(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            FraudDecisionEvent event = mapper.readValue(record.value(), FraudDecisionEvent.class);
            if ("BLOCK".equals(event.decision())) {
                log.warn("FRAUD_ALERT_BLOCK",
                        StructuredArguments.kv("transactionId", event.transactionId()),
                        StructuredArguments.kv("merchantId", event.merchantId()),
                        StructuredArguments.kv("amount", event.amount()),
                        StructuredArguments.kv("currency", event.currency()),
                        StructuredArguments.kv("fraudScore", event.fraudScore()),
                        StructuredArguments.kv("decisionLayer", event.decisionLayer()),
                        StructuredArguments.kv("blockedReason", event.blockedReason()),
                        StructuredArguments.kv("processingLatencyMs", event.processingLatencyMs()));
            } else if ("REVIEW".equals(event.decision())) {
                log.info("FRAUD_ALERT_REVIEW",
                        StructuredArguments.kv("transactionId", event.transactionId()),
                        StructuredArguments.kv("fraudScore", event.fraudScore()));
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process alert at offset {}", record.offset(), e);
            ack.acknowledge();
        }
    }
}
