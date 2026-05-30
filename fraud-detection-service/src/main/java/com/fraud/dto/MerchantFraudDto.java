package com.fraud.dto;

public record MerchantFraudDto(String merchantId, long total, long blocked, double fraudRate) {
}
