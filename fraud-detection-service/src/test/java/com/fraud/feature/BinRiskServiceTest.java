package com.fraud.feature;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = BinRiskService.class)
class BinRiskServiceTest {

    @Autowired
    private BinRiskService service;

    @Test
    void loadsBinTable() {
        assertThat(service.size()).isGreaterThan(450);
        assertThat(service.riskFor("notarealbin")).isEqualTo(0.1);
    }
}
