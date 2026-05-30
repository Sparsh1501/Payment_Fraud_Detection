package com.fraud.decision;

import com.fraud.config.FraudProperties;
import com.fraud.dto.FeatureVector;
import com.fraud.dto.PaymentEvent;
import com.fraud.dto.ScoreResponse;
import com.fraud.feature.FeatureEngineeringService;
import com.fraud.feature.VelocityService;
import com.fraud.metrics.FraudMetrics;
import com.fraud.scoring.MlScoringClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * Three-layer decision engine: hard rules, ML score, post-decision velocity update.
 */
@Slf4j
@Service
public class DecisionEngine {

    private final FraudProperties properties;
    private final FeatureEngineeringService featureEngineering;
    private final MlScoringClient mlClient;
    private final VelocityService velocityService;
    private final FraudMetrics metrics;

    public DecisionEngine(FraudProperties properties,
                          FeatureEngineeringService featureEngineering,
                          MlScoringClient mlClient,
                          VelocityService velocityService,
                          FraudMetrics metrics) {
        this.properties = properties;
        this.featureEngineering = featureEngineering;
        this.mlClient = mlClient;
        this.velocityService = velocityService;
        this.metrics = metrics;
    }

    public DecisionContext decide(PaymentEvent event) {
        long pipelineStart = System.nanoTime();
        Instant ts = event.timestamp() != null ? event.timestamp() : Instant.now();
        long nowMillis = ts.toEpochMilli();

        // -- Layer 1: hard block rules (no ML invocation) --------------------
        DecisionResult hardBlock = evaluateHardRules(event, nowMillis);
        if (hardBlock != null) {
            metrics.recordVelocityHit(hardBlock.getBlockedReason());
            updateVelocityAndMetrics(event, hardBlock, pipelineStart, nowMillis);
            return new DecisionContext(hardBlock, null);
        }

        // -- Build feature vector and call ML --------------------------------
        long featStart = System.nanoTime();
        FeatureVector features = featureEngineering.build(event);
        metrics.recordStageLatency("featureEngineering", System.nanoTime() - featStart);

        Optional<ScoreResponse> response;
        try {
            response = mlClient.score(event.transactionId(), features);
        } catch (Exception e) {
            log.warn("ML call threw for tx {}: {}", event.transactionId(), e.getMessage());
            response = Optional.empty();
        }

        DecisionResult result;
        if (response.isEmpty()) {
            result = DecisionResult.fallbackReview(
                    "ML service unavailable; fallback=" + properties.getFallbackOnMlFailure());
        } else {
            ScoreResponse score = response.get();
            metrics.recordScore(score.fraudScore());
            result = applyMlThresholds(score);
        }

        updateVelocityAndMetrics(event, result, pipelineStart, nowMillis);
        return new DecisionContext(result, features);
    }

    private DecisionResult evaluateHardRules(PaymentEvent event, long nowMillis) {
        FraudProperties.HardBlock hb = properties.getHardBlock();

        // Rule 1: large amount on a brand-new customer.
        boolean newCustomer = Boolean.TRUE.equals(event.isNewCustomer())
                || (event.accountAgeDays() != null
                && event.accountAgeDays() < hb.getNewCustomerMaxAccountAgeDays());
        BigDecimal amount = event.amount();
        if (newCustomer && amount != null
                && amount.compareTo(BigDecimal.valueOf(hb.getNewCustomerAmountLimit())) > 0) {
            return DecisionResult.ruleBlock(
                    "HARD_RULE_NEW_CUSTOMER_HIGH_AMOUNT");
        }

        // Rule 2: device velocity in last hour.
        long deviceHits = velocityService.deviceVelocity1h(event.deviceId(), nowMillis);
        if (deviceHits > hb.getDeviceVelocity1hLimit()) {
            return DecisionResult.ruleBlock("HARD_RULE_DEVICE_VELOCITY_1H");
        }

        // Rule 3: BIN blocklist.
        if (event.cardBin() != null && hb.blocklistAsSet().contains(event.cardBin())) {
            return DecisionResult.ruleBlock("HARD_RULE_BIN_BLOCKLIST");
        }

        return null;
    }

    private DecisionResult applyMlThresholds(ScoreResponse score) {
        double s = score.fraudScore();
        if (s >= properties.getScoreThresholdBlock()) {
            return DecisionResult.fromMl(score, Decision.BLOCK, "ML_BLOCK_HIGH_SCORE");
        }
        if (s >= properties.getScoreThresholdReview()) {
            return DecisionResult.fromMl(score, Decision.REVIEW, "ML_REVIEW_MEDIUM_SCORE");
        }
        return DecisionResult.fromMl(score, Decision.ALLOW, null);
    }

    private void updateVelocityAndMetrics(PaymentEvent event,
                                          DecisionResult result,
                                          long pipelineStart,
                                          long nowMillis) {
        // Layer 3: always update velocity counters (helps later transactions).
        velocityService.record(
                event.customerKey(),
                event.deviceId(),
                event.transactionId(),
                event.amount(),
                nowMillis
        );

        long latencyNanos = System.nanoTime() - pipelineStart;
        metrics.recordPipelineLatency(latencyNanos);
        metrics.recordDecision(
                result.getDecision().name(),
                result.getLayer().name(),
                event.merchantId()
        );

        long latencyMs = latencyNanos / 1_000_000L;
        if (latencyMs > 50) {
            log.warn("Pipeline latency exceeded SLA: tx={} latencyMs={}",
                    event.transactionId(), latencyMs);
        }
    }

    public record DecisionContext(DecisionResult result, FeatureVector features) {
    }
}
