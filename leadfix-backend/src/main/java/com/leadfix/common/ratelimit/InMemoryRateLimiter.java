package com.leadfix.common.ratelimit;

import java.time.Clock;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class InMemoryRateLimiter {

    private static final long CLEANUP_INTERVAL_NANOS = 60_000_000_000L;

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final Clock clock;
    private volatile long lastCleanupNanos;

    public InMemoryRateLimiter() {
        this(Clock.systemUTC());
    }

    InMemoryRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public RateLimitResult consume(String key, RateLimitRule rule) {
        long nowNanos = nowNanos();
        cleanupIfNeeded(nowNanos, rule);

        Bucket bucket = buckets.computeIfAbsent(key, ignored -> new Bucket(rule.capacity(), nowNanos));
        synchronized (bucket) {
            refill(bucket, rule, nowNanos);
            if (bucket.tokens >= 1.0d) {
                bucket.tokens -= 1.0d;
                bucket.lastSeenNanos = nowNanos;
                return new RateLimitResult(true, rule.capacity(), (int) Math.floor(bucket.tokens), resetEpochSeconds(nowNanos, bucket, rule));
            }

            bucket.lastSeenNanos = nowNanos;
            return new RateLimitResult(false, rule.capacity(), 0, resetEpochSeconds(nowNanos, bucket, rule));
        }
    }

    private void refill(Bucket bucket, RateLimitRule rule, long nowNanos) {
        long elapsed = nowNanos - bucket.lastRefillNanos;
        if (elapsed <= 0L) {
            return;
        }

        double refillNanos = rule.refillPeriod().toNanos();
        double tokensToAdd = elapsed * (double) rule.capacity() / refillNanos;
        if (tokensToAdd > 0.0d) {
            bucket.tokens = Math.min(rule.capacity(), bucket.tokens + tokensToAdd);
            bucket.lastRefillNanos = nowNanos;
        }
    }

    private long resetEpochSeconds(long nowNanos, Bucket bucket, RateLimitRule rule) {
        if (bucket.tokens >= 1.0d) {
            return clock.instant().getEpochSecond();
        }

        double neededTokens = 1.0d - bucket.tokens;
        long nanosUntilNextToken = (long) Math.ceil(neededTokens * rule.refillPeriod().toNanos() / rule.capacity());
        return clock.instant().plusNanos(Math.max(0L, nanosUntilNextToken)).getEpochSecond();
    }

    private void cleanupIfNeeded(long nowNanos, RateLimitRule rule) {
        if (nowNanos - lastCleanupNanos < CLEANUP_INTERVAL_NANOS) {
            return;
        }
        lastCleanupNanos = nowNanos;

        long staleAfterNanos = Math.max(rule.refillPeriod().toNanos() * 2L, CLEANUP_INTERVAL_NANOS);
        Iterator<Map.Entry<String, Bucket>> iterator = buckets.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Bucket> entry = iterator.next();
            if (nowNanos - entry.getValue().lastSeenNanos > staleAfterNanos) {
                iterator.remove();
            }
        }
    }

    private long nowNanos() {
        return clock.instant().getEpochSecond() * 1_000_000_000L + clock.instant().getNano();
    }

    private static final class Bucket {
        private double tokens;
        private long lastRefillNanos;
        private long lastSeenNanos;

        private Bucket(int capacity, long nowNanos) {
            this.tokens = capacity;
            this.lastRefillNanos = nowNanos;
            this.lastSeenNanos = nowNanos;
        }
    }
}
