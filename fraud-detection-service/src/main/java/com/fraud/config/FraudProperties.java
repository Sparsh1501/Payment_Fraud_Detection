package com.fraud.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Data
@Component
@ConfigurationProperties(prefix = "fraud")
public class FraudProperties {

    private double scoreThresholdBlock = 0.7;
    private double scoreThresholdReview = 0.4;
    private long velocityWindow1h = 3600;
    private long velocityWindow24h = 86400;
    private String fallbackOnMlFailure = "REVIEW";
    private HardBlock hardBlock = new HardBlock();

    @Data
    public static class HardBlock {
        private double newCustomerAmountLimit = 500000;
        private int newCustomerMaxAccountAgeDays = 7;
        private int deviceVelocity1hLimit = 10;
        private String binBlocklist = "";

        public Set<String> blocklistAsSet() {
            if (binBlocklist == null || binBlocklist.isBlank()) {
                return new HashSet<>();
            }
            return new HashSet<>(Arrays.asList(binBlocklist.split("\\s*,\\s*")));
        }
    }
}
