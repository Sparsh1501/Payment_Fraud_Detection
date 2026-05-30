package com.fraud.scoring;

import com.fraud.config.MlServiceProperties;
import com.fraud.dto.FeatureVector;
import com.fraud.dto.ScoreRequest;
import com.fraud.dto.ScoreResponse;
import com.fraud.metrics.FraudMetrics;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * HTTP client for the Python ML scoring service. Wrapped in a circuit breaker;
 * any failure returns {@link Optional#empty()} so the decision engine can fall
 * back to a safe REVIEW decision instead of dropping the transaction.
 */
@Slf4j
@Component
public class MlScoringClient {

    private final RestClient mlRestClient;
    private final MlServiceProperties properties;
    private final FraudMetrics metrics;

    public MlScoringClient(RestClient mlRestClient,
                           MlServiceProperties properties,
                           FraudMetrics metrics) {
        this.mlRestClient = mlRestClient;
        this.properties = properties;
        this.metrics = metrics;
    }

    @CircuitBreaker(name = "mlScoring", fallbackMethod = "scoreFallback")
    public Optional<ScoreResponse> score(String transactionId, FeatureVector features) {
        long start = System.nanoTime();
        try {
            ScoreResponse response = mlRestClient.post()
                    .uri("/api/v1/score")
                    .body(new ScoreRequest(transactionId, features))
                    .retrieve()
                    .body(ScoreResponse.class);
            return Optional.ofNullable(response);
        } finally {
            metrics.recordMlLatency(System.nanoTime() - start);
        }
    }

    @SuppressWarnings("unused")
    private Optional<ScoreResponse> scoreFallback(String transactionId,
                                                  FeatureVector features,
                                                  Throwable t) {
        log.warn("ML scoring failed for tx {} ({}). Falling back to REVIEW.",
                transactionId, t.getMessage());
        return Optional.empty();
    }
}
