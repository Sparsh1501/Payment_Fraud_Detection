package com.fraud.producer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraud.config.KafkaTopicConfig;
import com.fraud.dto.FraudDecisionEvent;
import com.fraud.dto.PaymentEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class DecisionProducer {

    private final KafkaTemplate<String, String> template;
    private final ObjectMapper mapper;

    public DecisionProducer(KafkaTemplate<String, String> template, ObjectMapper mapper) {
        this.template = template;
        this.mapper = mapper;
    }

    public void publishDecision(FraudDecisionEvent event) {
        send(KafkaTopicConfig.FRAUD_DECISIONS, event.transactionId(), event);
    }

    public void publishAlert(FraudDecisionEvent event) {
        send(KafkaTopicConfig.FRAUD_ALERTS, event.transactionId(), event);
    }

    public void publishToDlq(PaymentEvent event, String failureReason) {
        try {
            String payload = mapper.writeValueAsString(new DlqEnvelope(event, failureReason));
            template.send(KafkaTopicConfig.PAYMENT_EVENTS_DLQ,
                    event != null ? event.transactionId() : "unknown",
                    payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialise DLQ payload", e);
        }
    }

    private void send(String topic, String key, Object payload) {
        try {
            String json = mapper.writeValueAsString(payload);
            template.send(topic, key, json);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialise payload for topic {}", topic, e);
        }
    }

    public record DlqEnvelope(PaymentEvent event, String failureReason) {
    }
}
