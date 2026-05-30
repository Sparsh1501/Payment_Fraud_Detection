package com.fraud.feature;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads a static CSV of card BIN risk scores (0..1) into memory at startup.
 */
@Slf4j
@Service
public class BinRiskService {

    private final Map<String, Double> binRisk = new HashMap<>();
    private static final double DEFAULT_RISK = 0.1;

    @PostConstruct
    void load() {
        ClassPathResource resource = new ClassPathResource("data/bin_risk.csv");
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine(); // header
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    binRisk.put(parts[0].trim(), Double.parseDouble(parts[1].trim()));
                }
            }
            log.info("Loaded {} BIN risk entries", binRisk.size());
        } catch (Exception e) {
            log.error("Failed to load BIN risk table", e);
        }
    }

    public double riskFor(String cardBin) {
        if (cardBin == null) {
            return DEFAULT_RISK;
        }
        return binRisk.getOrDefault(cardBin, DEFAULT_RISK);
    }

    public int size() {
        return binRisk.size();
    }
}
