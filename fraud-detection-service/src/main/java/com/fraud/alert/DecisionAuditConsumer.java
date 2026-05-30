package com.fraud.alert;

import com.fraud.config.KafkaTopicConfig;
import com.fraud.dto.FraudDecisionEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Confirms downstream readiness: consuming the {@code fraud.decisions} topic
 * (e.g. for a payment authorisation service) is the boundary between this
 * pipeline and the rest of the platform. Here we just observe + log so the
 * topic has at least one configured consumer for end-to-end testing.
 */
@Slf4j
@Component
public class DecisionAuditConsumer {

    private final ObjectMapper mapper;

    public DecisionAuditConsumer(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @KafkaListener(
            topics = KafkaTopicConfig.FRAUD_DECISIONS,
            groupId = "fraud-decisions-audit",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onDecision(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            FraudDecisionEvent event = mapper.readValue(record.value(), FraudDecisionEvent.class);
            log.debug("Decision audit: tx={} decision={} layer={} latencyMs={}",
                    event.transactionId(), event.decision(),
                    event.decisionLayer(), event.processingLatencyMs());
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Decision audit failed at offset {}", record.offset(), e);
            ack.acknowledge();
        }
    }
}
