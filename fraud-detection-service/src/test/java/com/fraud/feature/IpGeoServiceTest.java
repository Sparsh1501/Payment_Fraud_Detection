package com.fraud.feature;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IpGeoServiceTest {

    private final IpGeoService service = new IpGeoService();

    @Test
    void mismatchDetected() {
        assertThat(service.ipCountryMismatch("103.10.20.30", "IN")).isEqualTo(0);
        assertThat(service.ipCountryMismatch("8.8.8.8", "IN")).isEqualTo(1);
    }

    @Test
    void missingFieldsAreSafe() {
        assertThat(service.ipCountryMismatch(null, "IN")).isEqualTo(0);
        assertThat(service.ipCountryMismatch("8.8.8.8", null)).isEqualTo(0);
    }
}
