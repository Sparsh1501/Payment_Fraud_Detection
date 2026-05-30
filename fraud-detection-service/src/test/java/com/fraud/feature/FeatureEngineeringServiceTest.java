package com.fraud.feature;

import com.fraud.dto.FeatureVector;
import com.fraud.dto.PaymentEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FeatureEngineeringServiceTest {

    private VelocityService velocity;
    private BinRiskService bin;
    private IpGeoService geo;
    private FeatureEngineeringService service;

    @BeforeEach
    void setUp() {
        velocity = mock(VelocityService.class);
        bin = mock(BinRiskService.class);
        geo = mock(IpGeoService.class);
        service = new FeatureEngineeringService(velocity, bin, geo);
    }

    @Test
    void buildsAllThirteenFeaturesDeterministically() {
        Instant ts = ZonedDateTime.of(2025, 6, 14, 23, 30, 0, 0, ZoneOffset.UTC).toInstant(); // Saturday
        PaymentEvent event = new PaymentEvent(
                "evt", "tx-1", "merchant-1",
                new BigDecimal("12000.00"), "INR", "UPI",
                "411111", "1234", "US",
                "103.10.20.30", "device-1", "ua",
                "IN", "IN",
                "user@example.com", null,
                true, 3,
                ts
        );

        when(velocity.customerVelocity("user@example.com", 3600, ts.toEpochMilli())).thenReturn(2L);
        when(velocity.customerVelocity("user@example.com", 86400, ts.toEpochMilli())).thenReturn(8L);
        when(velocity.customerAvgAmount("user@example.com")).thenReturn(4000.0);
        when(bin.riskFor("411111")).thenReturn(0.42);
        when(geo.ipCountryMismatch("103.10.20.30", "IN")).thenReturn(0);

        FeatureVector fv = service.build(event);

        assertThat(fv.amountLog()).isCloseTo(Math.log1p(12000.0), org.assertj.core.data.Offset.offset(1e-3));
        assertThat(fv.hourOfDay()).isEqualTo(23);
        assertThat(fv.dayOfWeek()).isEqualTo(6);
        assertThat(fv.isWeekend()).isEqualTo(1);
        assertThat(fv.isInternational()).isEqualTo(1);
        assertThat(fv.isNewCustomer()).isEqualTo(1);
        assertThat(fv.accountAgeDays()).isEqualTo(3);
        assertThat(fv.velocity1h()).isEqualTo(2);
        assertThat(fv.velocity24h()).isEqualTo(8);
        assertThat(fv.amountVsAvg()).isCloseTo(3.0, org.assertj.core.data.Offset.offset(1e-3));
        assertThat(fv.cardBinRiskScore()).isEqualTo(0.42);
        assertThat(fv.paymentMethodEncoded()).isEqualTo(1);
        assertThat(fv.ipCountryMismatch()).isEqualTo(0);
    }

    @Test
    void encodePaymentMethod() {
        assertThat(FeatureEngineeringService.encodePaymentMethod("CARD")).isEqualTo(0);
        assertThat(FeatureEngineeringService.encodePaymentMethod("UPI")).isEqualTo(1);
        assertThat(FeatureEngineeringService.encodePaymentMethod("NETBANKING")).isEqualTo(2);
        assertThat(FeatureEngineeringService.encodePaymentMethod("WALLET")).isEqualTo(3);
        assertThat(FeatureEngineeringService.encodePaymentMethod("UNKNOWN")).isEqualTo(0);
        assertThat(FeatureEngineeringService.encodePaymentMethod(null)).isEqualTo(0);
    }

    @Test
    void noCustomerHistoryGivesAvgRatioOne() {
        Instant ts = Instant.parse("2025-01-01T10:00:00Z");
        PaymentEvent event = new PaymentEvent(
                "e", "tx", "m", new BigDecimal("100"), "INR", "CARD",
                "999", "1", "IN", "1.1.1.1", "d", "ua",
                "IN", "IN", "u@x.com", null, false, 100, ts
        );
        when(velocity.customerAvgAmount("u@x.com")).thenReturn(null);
        when(bin.riskFor("999")).thenReturn(0.0);
        when(geo.ipCountryMismatch("1.1.1.1", "IN")).thenReturn(0);

        FeatureVector fv = service.build(event);
        assertThat(fv.amountVsAvg()).isEqualTo(1.0);
    }
}
