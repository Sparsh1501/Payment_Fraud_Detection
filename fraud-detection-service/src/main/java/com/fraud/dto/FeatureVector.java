package com.fraud.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The 13 engineered features sent to the ML scoring service.
 * Field names match the Python contract exactly (snake_case JSON).
 */
public record FeatureVector(
        @JsonProperty("amount_log") double amountLog,
        @JsonProperty("hour_of_day") int hourOfDay,
        @JsonProperty("day_of_week") int dayOfWeek,
        @JsonProperty("is_weekend") int isWeekend,
        @JsonProperty("is_international") int isInternational,
        @JsonProperty("is_new_customer") int isNewCustomer,
        @JsonProperty("account_age_days") int accountAgeDays,
        @JsonProperty("velocity_1h") int velocity1h,
        @JsonProperty("velocity_24h") int velocity24h,
        @JsonProperty("amount_vs_avg") double amountVsAvg,
        @JsonProperty("card_bin_risk_score") double cardBinRiskScore,
        @JsonProperty("payment_method_encoded") int paymentMethodEncoded,
        @JsonProperty("ip_country_mismatch") int ipCountryMismatch
) {
}
