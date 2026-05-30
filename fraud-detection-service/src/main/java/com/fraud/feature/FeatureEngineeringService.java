package com.fraud.feature;

import com.fraud.dto.FeatureVector;
import com.fraud.dto.PaymentEvent;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

/**
 * Transforms a raw {@link PaymentEvent} into the 13-dimensional numeric
 * feature vector expected by the ML model. Pure and deterministic given the
 * event plus the velocity/avg lookups it is handed.
 */
@Service
public class FeatureEngineeringService {

    private final VelocityService velocityService;
    private final BinRiskService binRiskService;
    private final IpGeoService ipGeoService;

    public FeatureEngineeringService(VelocityService velocityService,
                                     BinRiskService binRiskService,
                                     IpGeoService ipGeoService) {
        this.velocityService = velocityService;
        this.binRiskService = binRiskService;
        this.ipGeoService = ipGeoService;
    }

    public FeatureVector build(PaymentEvent event) {
        Instant ts = event.timestamp() != null ? event.timestamp() : Instant.now();
        long nowMillis = ts.toEpochMilli();
        ZonedDateTime zdt = ts.atZone(ZoneOffset.UTC);

        double amount = event.amount() != null ? event.amount().doubleValue() : 0.0;
        double amountLog = Math.log1p(Math.max(0.0, amount));

        int hourOfDay = zdt.getHour();
        int dayOfWeek = zdt.getDayOfWeek().getValue() % 7; // Monday=1..Sunday=7 -> 1..0
        int isWeekend = (dayOfWeek == 0 || dayOfWeek == 6) ? 1 : 0;

        int isInternational = isInternational(event);
        int isNewCustomer = Boolean.TRUE.equals(event.isNewCustomer()) ? 1 : 0;
        int accountAgeDays = event.accountAgeDays() != null ? event.accountAgeDays() : 0;

        String customerKey = event.customerKey();
        long velocity1h = velocityService.customerVelocity(customerKey, 3600, nowMillis);
        long velocity24h = velocityService.customerVelocity(customerKey, 86400, nowMillis);

        double amountVsAvg = amountVsAvg(customerKey, amount);

        double binRisk = binRiskService.riskFor(event.cardBin());
        int paymentMethodEncoded = encodePaymentMethod(event.paymentMethod());
        int ipMismatch = ipGeoService.ipCountryMismatch(event.ipAddress(), event.billingCountry());

        return new FeatureVector(
                round(amountLog),
                hourOfDay,
                dayOfWeek,
                isWeekend,
                isInternational,
                isNewCustomer,
                accountAgeDays,
                (int) velocity1h,
                (int) velocity24h,
                round(amountVsAvg),
                round(binRisk),
                paymentMethodEncoded,
                ipMismatch
        );
    }

    private int isInternational(PaymentEvent event) {
        if (event.cardCountry() == null || event.billingCountry() == null) {
            return 0;
        }
        return event.cardCountry().equalsIgnoreCase(event.billingCountry()) ? 0 : 1;
    }

    private double amountVsAvg(String customerKey, double amount) {
        Double avg = velocityService.customerAvgAmount(customerKey);
        if (avg == null || avg <= 0.0) {
            return 1.0; // no history -> treat as average
        }
        return amount / avg;
    }

    static int encodePaymentMethod(String method) {
        if (method == null) {
            return 0;
        }
        return switch (method.toUpperCase()) {
            case "CARD" -> 0;
            case "UPI" -> 1;
            case "NETBANKING" -> 2;
            case "WALLET" -> 3;
            default -> 0;
        };
    }

    private static double round(double v) {
        return Math.round(v * 1_000_000.0) / 1_000_000.0;
    }
}
