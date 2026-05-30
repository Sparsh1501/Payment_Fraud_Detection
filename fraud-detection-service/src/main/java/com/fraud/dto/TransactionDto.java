package com.fraud.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionDto(
        String transactionId,
        String merchantId,
        BigDecimal amount,
        String currency,
        String paymentMethod,
        Double fraudScore,
        String decision,
        String decisionLayer,
        String blockedReason,
        Long processingLatencyMs,
        Instant createdAt
) {
}
