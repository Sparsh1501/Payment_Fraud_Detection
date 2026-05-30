package com.fraud.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Central Micrometer instrumentation for the fraud pipeline.
 */
@Component
public class FraudMetrics {

    private final MeterRegistry registry;

    public FraudMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void recordDecision(String decision, String decisionLayer, String merchantId) {
        Counter.builder("fraud.decisions.total")
                .tag("decision", decision)
                .tag("decisionLayer", decisionLayer)
                .tag("merchantId", merchantId == null ? "unknown" : merchantId)
                .register(registry)
                .increment();
    }

    public void recordPipelineLatency(long nanos) {
        registry.timer("fraud.pipeline.latency").record(nanos, TimeUnit.NANOSECONDS);
    }

    public void recordMlLatency(long nanos) {
        registry.timer("fraud.ml.latency").record(nanos, TimeUnit.NANOSECONDS);
    }

    public Timer.Sample start() {
        return Timer.start(registry);
    }

    public void recordScore(double score) {
        String bucket;
        if (score < 0.3) {
            bucket = "0-0.3";
        } else if (score < 0.5) {
            bucket = "0.3-0.5";
        } else if (score < 0.7) {
            bucket = "0.5-0.7";
        } else {
            bucket = "0.7-1.0";
        }
        registry.counter("fraud.score.distribution", "bucket", bucket).increment();
    }

    public void recordVelocityHit(String rule) {
        registry.counter("fraud.velocity.hits", "rule", rule).increment();
    }

    public void recordStageLatency(String stage, long nanos) {
        registry.timer("fraud.stage.latency", "stage", stage).record(nanos, TimeUnit.NANOSECONDS);
    }
}
