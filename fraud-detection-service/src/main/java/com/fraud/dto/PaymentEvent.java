package com.fraud.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Raw incoming payment event consumed from the {@code payment.events} topic.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentEvent(
        String eventId,
        String transactionId,
        String merchantId,
        BigDecimal amount,
        String currency,
        String paymentMethod,
        String cardBin,
        String cardLast4,
        String cardCountry,
        String ipAddress,
        String deviceId,
        String userAgent,
        String billingCountry,
        String shippingCountry,
        String customerEmail,
        String customerPhone,
        Boolean isNewCustomer,
        Integer accountAgeDays,
        Instant timestamp
) {
    /** Stable customer key for velocity tracking (falls back to email then device). */
    public String customerKey() {
        if (customerEmail != null && !customerEmail.isBlank()) {
            return customerEmail;
        }
        if (customerPhone != null && !customerPhone.isBlank()) {
            return customerPhone;
        }
        return deviceId != null ? deviceId : "unknown";
    }
}
