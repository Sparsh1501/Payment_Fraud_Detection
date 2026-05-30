package com.fraud.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScoreResponse(
        String transactionId,
        double fraudScore,
        boolean isFraud,
        String confidence,
        double inferenceLatencyMs,
        String modelVersion
) {
}
