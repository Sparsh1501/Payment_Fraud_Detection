package com.fraud.feature;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Velocity counters and rolling amount statistics backed by Redis.
 *
 * <p>Per-customer and per-device transaction timestamps live in sorted sets
 * (score = epoch millis). Counts over a window use ZCOUNT after trimming
 * expired members. A rolling 30-day amount sum/count hash powers the
 * {@code amount_vs_avg} feature.</p>
 */
@Slf4j
@Service
public class VelocityService {

    private static final String CUST_VEL_PREFIX = "vel:cust:";
    private static final String DEVICE_VEL_PREFIX = "vel:dev:";
    private static final String AMT_STAT_PREFIX = "amtstat:";
    private static final Duration RETENTION = Duration.ofHours(25);
    private static final Duration AMT_RETENTION = Duration.ofDays(30);

    private final StringRedisTemplate redis;

    public VelocityService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public long customerVelocity(String customerKey, long windowSeconds, long nowMillis) {
        return countWithin(CUST_VEL_PREFIX + customerKey, windowSeconds, nowMillis);
    }

    public long deviceVelocity1h(String deviceId, long nowMillis) {
        if (deviceId == null) {
            return 0;
        }
        return countWithin(DEVICE_VEL_PREFIX + deviceId, 3600, nowMillis);
    }

    private long countWithin(String key, long windowSeconds, long nowMillis) {
        long windowStart = nowMillis - windowSeconds * 1000L;
        try {
            // Trim entries older than the longest retention window we keep.
            redis.opsForZSet().removeRangeByScore(key, 0, nowMillis - RETENTION.toMillis());
            Long count = redis.opsForZSet().count(key, windowStart, nowMillis);
            return count == null ? 0 : count;
        } catch (Exception e) {
            log.warn("Redis velocity query failed for {}: {}", key, e.getMessage());
            return 0;
        }
    }

    /** Records a processed transaction for both customer and device velocity. */
    public void record(String customerKey, String deviceId, String transactionId,
                       BigDecimal amount, long nowMillis) {
        try {
            String custKey = CUST_VEL_PREFIX + customerKey;
            redis.opsForZSet().add(custKey, transactionId, nowMillis);
            redis.expire(custKey, RETENTION.toSeconds(), TimeUnit.SECONDS);

            if (deviceId != null) {
                String devKey = DEVICE_VEL_PREFIX + deviceId;
                redis.opsForZSet().add(devKey, transactionId, nowMillis);
                redis.expire(devKey, RETENTION.toSeconds(), TimeUnit.SECONDS);
            }

            updateAmountStats(customerKey, amount);
        } catch (Exception e) {
            log.warn("Redis velocity update failed for {}: {}", customerKey, e.getMessage());
        }
    }

    private void updateAmountStats(String customerKey, BigDecimal amount) {
        if (amount == null) {
            return;
        }
        String key = AMT_STAT_PREFIX + customerKey;
        redis.opsForHash().increment(key, "sum", amount.doubleValue());
        redis.opsForHash().increment(key, "count", 1);
        redis.expire(key, AMT_RETENTION.toSeconds(), TimeUnit.SECONDS);
    }

    /** Customer's rolling average amount, or {@code null} if no history. */
    public Double customerAvgAmount(String customerKey) {
        try {
            String key = AMT_STAT_PREFIX + customerKey;
            Object sumObj = redis.opsForHash().get(key, "sum");
            Object countObj = redis.opsForHash().get(key, "count");
            if (sumObj == null || countObj == null) {
                return null;
            }
            double sum = Double.parseDouble(sumObj.toString());
            double count = Double.parseDouble(countObj.toString());
            return count > 0 ? sum / count : null;
        } catch (Exception e) {
            log.warn("Redis avg-amount lookup failed for {}: {}", customerKey, e.getMessage());
            return null;
        }
    }
}
