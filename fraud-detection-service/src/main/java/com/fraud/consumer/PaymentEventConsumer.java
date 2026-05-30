package com.fraud.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraud.config.KafkaTopicConfig;
import com.fraud.decision.DecisionOrchestrator;
import com.fraud.dto.PaymentEvent;
import com.fraud.producer.DecisionProducer;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class PaymentEventConsumer {

    private static final int MAX_RETRIES = 3;

    private final ObjectMapper mapper;
    private final DecisionOrchestrator orchestrator;
    private final DecisionProducer producer;

    public PaymentEventConsumer(ObjectMapper mapper,
                                DecisionOrchestrator orchestrator,
                                DecisionProducer producer) {
        this.mapper = mapper;
        this.orchestrator = orchestrator;
        this.producer = producer;
    }

    @KafkaListener(
            topics = KafkaTopicConfig.PAYMENT_EVENTS,
            groupId = "fraud-detection-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment ack) {
        PaymentEvent event = null;
        Exception lastError = null;

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                if (event == null) {
                    event = mapper.readValue(record.value(), PaymentEvent.class);
                }
                orchestrator.process(event);
                ack.acknowledge();
                return;
            } catch (Exception e) {
                lastError = e;
                log.warn("Processing attempt {} failed for offset {}: {}",
                        attempt, record.offset(), e.getMessage());
                sleep(50L * attempt);
            }
        }

        log.error("Giving up on record at offset {} after {} retries; sending to DLQ",
                record.offset(), MAX_RETRIES, lastError);
        producer.publishToDlq(event,
                lastError != null ? lastError.getClass().getSimpleName() + ": " + lastError.getMessage()
                        : "unknown error");
        ack.acknowledge();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
