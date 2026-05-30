package com.fraud.decision;

import com.fraud.config.FraudProperties;
import com.fraud.dto.FeatureVector;
import com.fraud.dto.PaymentEvent;
import com.fraud.dto.ScoreResponse;
import com.fraud.feature.FeatureEngineeringService;
import com.fraud.feature.VelocityService;
import com.fraud.metrics.FraudMetrics;
import com.fraud.scoring.MlScoringClient;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DecisionEngineTest {

    private FraudProperties properties;
    private FeatureEngineeringService featureEngineering;
    private MlScoringClient client;
    private VelocityService velocity;
    private FraudMetrics metrics;
    private DecisionEngine engine;

    private static final FeatureVector DUMMY = new FeatureVector(
            6.0, 12, 1, 0, 0, 0, 100, 1, 5, 1.0, 0.05, 0, 0);

    @BeforeEach
    void setUp() {
        properties = new FraudProperties();
        featureEngineering = mock(FeatureEngineeringService.class);
        client = mock(MlScoringClient.class);
        velocity = mock(VelocityService.class);
        metrics = new FraudMetrics(new SimpleMeterRegistry());
        engine = new DecisionEngine(properties, featureEngineering, client, velocity, metrics);

        when(featureEngineering.build(any())).thenReturn(DUMMY);
    }

    private PaymentEvent event(double amount, boolean newCustomer) {
        return new PaymentEvent(
                "e", "tx", "m1", new BigDecimal(String.valueOf(amount)), "INR", "CARD",
                "411111", "1", "IN", "1.1.1.1", "device-1", "ua",
                "IN", "IN", "u@x.com", null, newCustomer, newCustomer ? 1 : 100,
                Instant.now()
        );
    }

    @Test
    void hardBlockNewCustomerHighAmount() {
        PaymentEvent ev = event(750_000, true);
        DecisionEngine.DecisionContext ctx = engine.decide(ev);
        assertThat(ctx.result().getDecision()).isEqualTo(Decision.BLOCK);
        assertThat(ctx.result().getLayer()).isEqualTo(DecisionLayer.RULE);
        assertThat(ctx.result().getBlockedReason()).contains("NEW_CUSTOMER");
    }

    @Test
    void hardBlockDeviceVelocity() {
        when(velocity.deviceVelocity1h(anyString(), anyLong())).thenReturn(15L);
        PaymentEvent ev = event(1_000, false);
        DecisionEngine.DecisionContext ctx = engine.decide(ev);
        assertThat(ctx.result().getDecision()).isEqualTo(Decision.BLOCK);
        assertThat(ctx.result().getBlockedReason()).contains("DEVICE_VELOCITY");
    }

    @Test
    void hardBlockBinBlocklist() {
        properties.getHardBlock().setBinBlocklist("411111,222222");
        PaymentEvent ev = event(1_000, false);
        DecisionEngine.DecisionContext ctx = engine.decide(ev);
        assertThat(ctx.result().getDecision()).isEqualTo(Decision.BLOCK);
        assertThat(ctx.result().getBlockedReason()).contains("BIN_BLOCKLIST");
    }

    @Test
    void mlBlockOnHighScore() {
        when(client.score(anyString(), any())).thenReturn(Optional.of(
                new ScoreResponse("tx", 0.91, true, "HIGH", 5.0, "1.0.0")));
        PaymentEvent ev = event(1_000, false);
        DecisionEngine.DecisionContext ctx = engine.decide(ev);
        assertThat(ctx.result().getDecision()).isEqualTo(Decision.BLOCK);
        assertThat(ctx.result().getLayer()).isEqualTo(DecisionLayer.ML);
        assertThat(ctx.result().getFraudScore()).isEqualTo(0.91);
    }

    @Test
    void mlReviewOnMediumScore() {
        when(client.score(anyString(), any())).thenReturn(Optional.of(
                new ScoreResponse("tx", 0.55, false, "MEDIUM", 5.0, "1.0.0")));
        PaymentEvent ev = event(1_000, false);
        DecisionEngine.DecisionContext ctx = engine.decide(ev);
        assertThat(ctx.result().getDecision()).isEqualTo(Decision.REVIEW);
    }

    @Test
    void mlAllowOnLowScore() {
        when(client.score(anyString(), any())).thenReturn(Optional.of(
                new ScoreResponse("tx", 0.05, false, "LOW", 5.0, "1.0.0")));
        PaymentEvent ev = event(1_000, false);
        DecisionEngine.DecisionContext ctx = engine.decide(ev);
        assertThat(ctx.result().getDecision()).isEqualTo(Decision.ALLOW);
    }

    @Test
    void fallbackToReviewWhenMlEmpty() {
        when(client.score(anyString(), any())).thenReturn(Optional.empty());
        PaymentEvent ev = event(1_000, false);
        DecisionEngine.DecisionContext ctx = engine.decide(ev);
        assertThat(ctx.result().getDecision()).isEqualTo(Decision.REVIEW);
        assertThat(ctx.result().getLayer()).isEqualTo(DecisionLayer.COMBINED);
    }
}
