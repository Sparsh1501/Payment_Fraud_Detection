package com.fraud.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * Final decision published to the {@code fraud.decisions} topic.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record FraudDecisionEvent(
        String transactionId,
        String merchantId,
        java.math.BigDecimal amount,
        String currency,
        String paymentMethod,
        String decision,
        Double fraudScore,
        String decisionLayer,
        String blockedReason,
        long processingLatencyMs,
        Instant timestamp
) {
}
