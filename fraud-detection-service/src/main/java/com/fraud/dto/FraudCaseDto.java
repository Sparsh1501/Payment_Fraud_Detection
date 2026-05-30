package com.fraud.dto;

import com.fraud.entity.CaseStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record FraudCaseDto(
        Long id,
        String transactionId,
        String merchantId,
        BigDecimal amount,
        Double fraudScore,
        CaseStatus status,
        String analystNotes,
        Instant createdAt,
        Instant resolvedAt
) {
}
