package com.ratelimiter.redis;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ratelimiter.config.RateLimitConfig;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Local Burst Cache for handling traffic spikes.
 * 
 * WHY LOCAL CACHE FOR BURST HANDLING?
 * ====================================
 * 
 * 1. REDUCED REDIS LOAD:
 *    - Burst requests handled locally without Redis round-trips
 *    - Redis is used only for sustained rate limiting
 *    - Prevents Redis from becoming a bottleneck during spikes
 * 
 * 2. LOWER LATENCY:
 *    - Local memory access: nanoseconds
 *    - Redis access: milliseconds (network + processing)
 *    - Critical for high-throughput APIs
 * 
 * 3. GRACEFUL DEGRADATION:
 *    - If Redis is slow/unavailable, burst cache provides protection
 *    - Prevents complete service outage during Redis issues
 * 
 * HOW IT WORKS:
 * =============
 * 
 * 1. Each key gets a local burst allowance (e.g., 20 extra requests)
 * 2. When Redis denies a request, check local burst cache
 * 3. If burst tokens available, allow the request
 * 4. Burst tokens refill after TTL expires
 * 
 * TRADE-OFFS:
 * ===========
 * 
 * - PROS: Lower latency, reduced Redis load, graceful degradation
 * - CONS: Not globally coordinated, can slightly exceed limits
 * 
 * In practice, the slight over-allowance (burstLimit * numInstances) 
 * is acceptable for most use cases and worth the performance benefit.
 * 
 * EDGE LIMITER vs GLOBAL LIMITER:
 * ===============================
 * 
 * This is an "Edge Limiter" pattern:
 * - Each edge node (service instance) has its own burst cache
 * - Provides fast local decisions for most requests
 * - Falls back to global limiter (Redis) for sustained rate
 * 
 * Global Limiter (Redis):
 * - Single source of truth for rate limits
 * - Ensures accurate limits across all instances
 * - Slightly higher latency but perfect accuracy
 */
@Slf4j
@Component
public class LocalBurstCache {

    private final Cache<String, AtomicInteger> burstCache;
    private final RateLimitConfig config;
    
    // Metrics
    private final Counter burstHitCounter;
    private final Counter burstMissCounter;
    private final Counter burstExhaustedCounter;

    public LocalBurstCache(RateLimitConfig config, MeterRegistry meterRegistry) {
        this.config = config;

        // Build Caffeine cache with TTL
        // Entries expire after burstCacheTtlSeconds, then burst resets
        this.burstCache = Caffeine.newBuilder()
                .expireAfterWrite(config.getBurstCacheTtlSeconds(), TimeUnit.SECONDS)
                .maximumSize(100_000) // Max keys to prevent memory issues
                .recordStats() // Enable stats for monitoring
                .build();

        // Initialize metrics
        this.burstHitCounter = Counter.builder("rate_limiter.burst.hit")
                .description("Requests allowed by burst cache")
                .register(meterRegistry);

        this.burstMissCounter = Counter.builder("rate_limiter.burst.miss")
                .description("Requests not in burst cache")
                .register(meterRegistry);

        this.burstExhaustedCounter = Counter.builder("rate_limiter.burst.exhausted")
                .description("Burst tokens exhausted")
                .register(meterRegistry);

        log.info("LocalBurstCache initialized with burstLimit={}, ttl={}s",
                config.getBurstLimit(), config.getBurstCacheTtlSeconds());
    }

    /**
     * Try to consume a burst token for the given key.
     * 
     * This is called when Redis denies a request due to rate limit.
     * If burst tokens are available, the request is allowed anyway.
     * 
     * @param key Rate limit key
     * @return true if burst token consumed, false if exhausted
     */
    public boolean tryConsumeBurstToken(String key) {
        if (!config.isBurstCacheEnabled()) {
            return false;
        }

        // Get or create burst counter for this key
        AtomicInteger burstTokens = burstCache.get(key, 
                k -> new AtomicInteger(config.getBurstLimit()));

        // Try to decrement atomically
        int remaining = burstTokens.decrementAndGet();

        if (remaining >= 0) {
            log.debug("Burst token consumed for key={}, remaining={}", key, remaining);
            burstHitCounter.increment();
            return true;
        } else {
            // Restore the counter (we went negative)
            burstTokens.incrementAndGet();
            log.debug("Burst exhausted for key={}", key);
            burstExhaustedCounter.increment();
            return false;
        }
    }

    /**
     * Get remaining burst tokens for a key.
     * Returns null if key not in cache.
     */
    public Integer getRemainingBurstTokens(String key) {
        AtomicInteger tokens = burstCache.getIfPresent(key);
        return tokens != null ? Math.max(0, tokens.get()) : null;
    }

    /**
     * Reset burst tokens for a key.
     */
    public void resetBurstTokens(String key) {
        burstCache.invalidate(key);
        log.debug("Burst tokens reset for key={}", key);
    }

    /**
     * Clear all burst cache entries.
     */
    public void clearAll() {
        burstCache.invalidateAll();
        log.info("Burst cache cleared");
    }

    /**
     * Get cache statistics for monitoring.
     */
    public CacheStats getStats() {
        var stats = burstCache.stats();
        return new CacheStats(
                burstCache.estimatedSize(),
                stats.hitCount(),
                stats.missCount(),
                stats.hitRate()
        );
    }

    public record CacheStats(
            long size,
            long hitCount,
            long missCount,
            double hitRate
    ) {}
}

