package com.fraud.dto;

public record ModelPerformanceDto(
        long confirmedFraud,
        long falsePositives,
        long pendingReview,
        double precision,
        double recall
) {
}
