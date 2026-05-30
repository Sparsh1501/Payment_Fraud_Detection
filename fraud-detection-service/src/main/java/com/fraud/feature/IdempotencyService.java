package com.fraud.feature;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Ensures each transaction is processed exactly once. Uses Redis SETNX so
 * duplicate Kafka deliveries don't produce duplicate decisions.
 */
@Slf4j
@Service
public class IdempotencyService {

    private static final String PREFIX = "idem:tx:";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redis;

    public IdempotencyService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Returns true if this transaction was newly claimed (not seen before). */
    public boolean claim(String transactionId) {
        try {
            Boolean set = redis.opsForValue()
                    .setIfAbsent(PREFIX + transactionId, "1", TTL);
            return Boolean.TRUE.equals(set);
        } catch (Exception e) {
            // On Redis failure, fail open (process) rather than dropping events.
            log.warn("Idempotency claim failed for {}: {}", transactionId, e.getMessage());
            return true;
        }
    }

    public void release(String transactionId) {
        try {
            redis.delete(PREFIX + transactionId);
        } catch (Exception e) {
            log.warn("Idempotency release failed for {}: {}", transactionId, e.getMessage());
        }
    }
}
