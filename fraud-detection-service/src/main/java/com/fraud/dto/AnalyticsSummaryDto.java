package com.fraud.dto;

import java.math.BigDecimal;

public record AnalyticsSummaryDto(
        long totalTransactions,
        long blockedCount,
        long reviewCount,
        long allowCount,
        double fraudRatePercent,
        BigDecimal totalAmountSavedByBlocking
) {
}
