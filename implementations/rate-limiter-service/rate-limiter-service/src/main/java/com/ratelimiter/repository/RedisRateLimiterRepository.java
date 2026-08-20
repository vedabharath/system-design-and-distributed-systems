package com.ratelimiter.repository;

import com.ratelimiter.config.RateLimitConfig;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

/**
 * Redis Repository for Rate Limiter
 * 
 * This repository handles all Redis interactions for rate limiting.
 * It uses Lua scripts for atomic operations to prevent race conditions.
 * 
 * WHY REDIS FOR DISTRIBUTED RATE LIMITING?
 * =========================================
 * 
 * 1. SINGLE SOURCE OF TRUTH:
 *    - All service instances share the same Redis
 *    - Consistent rate limiting across the cluster
 *    - No need for instance-to-instance coordination
 * 
 * 2. HIGH PERFORMANCE:
 *    - In-memory storage: sub-millisecond latency
 *    - Can handle millions of rate limit checks per second
 *    - Connection pooling for efficient resource usage
 * 
 * 3. ATOMIC OPERATIONS:
 *    - Lua scripts ensure atomicity
 *    - No race conditions between read and write
 *    - Redis is single-threaded - natural serialization
 * 
 * 4. AUTOMATIC CLEANUP:
 *    - TTL on keys removes stale rate limit entries
 *    - No manual cleanup needed
 *    - Memory efficient
 * 
 * DISTRIBUTED COORDINATION:
 * =========================
 * Without Redis (or similar):
 * - Each instance tracks its own counts
 * - User could hit 100 requests * N instances = N * limit
 * - No coordination = no effective rate limiting
 * 
 * With Redis:
 * - Single counter shared by all instances
 * - User is limited to exactly the configured limit
 * - Lua script prevents race conditions
 */
@Slf4j
@Repository
public class RedisRateLimiterRepository {

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisScript<List> tokenBucketScript;
    private final RateLimitConfig config;
    
    // Metrics
    private final Timer redisOperationTimer;
    private final Counter redisSuccessCounter;
    private final Counter redisErrorCounter;

    public RedisRateLimiterRepository(
            RedisTemplate<String, Object> redisTemplate,
            RedisScript<List> tokenBucketScript,
            RateLimitConfig config,
            MeterRegistry meterRegistry) {
        this.redisTemplate = redisTemplate;
        this.tokenBucketScript = tokenBucketScript;
        this.config = config;

        // Initialize metrics
        this.redisOperationTimer = Timer.builder("rate_limiter.redis.operation")
                .description("Time spent on Redis rate limit operations")
                .register(meterRegistry);
        
        this.redisSuccessCounter = Counter.builder("rate_limiter.redis.success")
                .description("Successful Redis operations")
                .register(meterRegistry);
        
        this.redisErrorCounter = Counter.builder("rate_limiter.redis.error")
                .description("Failed Redis operations")
                .register(meterRegistry);
    }

    /**
     * Execute token bucket operation atomically in Redis.
     * 
     * This method:
     * 1. Constructs the Redis key
     * 2. Executes the Lua script atomically
     * 3. Returns the result: [allowed, remainingTokens, resetTime]
     * 
     * @param key Unique identifier (API key, user ID, etc.)
     * @param maxTokens Maximum tokens (bucket capacity)
     * @param windowSeconds Time window for refill
     * @param tokensToConsume Tokens to consume for this request
     * @return TokenBucketResult containing allowed status and token info
     */
    public TokenBucketResult checkRateLimit(
            String key, 
            int maxTokens, 
            int windowSeconds, 
            int tokensToConsume) {
        
        String redisKey = config.getKeyPrefix() + key;
        long currentTimeMs = System.currentTimeMillis();

        return redisOperationTimer.record(() -> {
            try {
                // Execute Lua script atomically
                // The script handles: refill, consume, and return remaining
                @SuppressWarnings("unchecked")
                List<Long> result = redisTemplate.execute(
                        tokenBucketScript,
                        Collections.singletonList(redisKey),
                        maxTokens,
                        windowSeconds,
                        tokensToConsume,
                        currentTimeMs
                );

                if (result == null || result.size() < 3) {
                    log.error("Invalid result from Redis script for key: {}", key);
                    redisErrorCounter.increment();
                    return TokenBucketResult.error("Invalid Redis response");
                }

                boolean allowed = result.get(0) == 1;
                long remainingTokens = result.get(1);
                long resetTimeMs = result.get(2);

                log.debug("Rate limit check for key={}: allowed={}, remaining={}, resetTime={}",
                        key, allowed, remainingTokens, resetTimeMs);

                redisSuccessCounter.increment();
                
                return new TokenBucketResult(allowed, remainingTokens, resetTimeMs, null);

            } catch (Exception e) {
                log.error("Redis error for key {}: {}", key, e.getMessage(), e);
                redisErrorCounter.increment();
                return TokenBucketResult.error("Redis error: " + e.getMessage());
            }
        });
    }

    /**
     * Reset rate limit for a specific key.
     * Useful for admin operations or testing.
     */
    public void resetRateLimit(String key) {
        String redisKey = config.getKeyPrefix() + key;
        redisTemplate.delete(redisKey);
        log.info("Reset rate limit for key: {}", key);
    }

    /**
     * Get current token count for a key without consuming.
     * Useful for monitoring and debugging.
     */
    public Long getCurrentTokens(String key) {
        String redisKey = config.getKeyPrefix() + key;
        Object tokens = redisTemplate.opsForHash().get(redisKey, "tokens");
        return tokens != null ? ((Number) tokens).longValue() : null;
    }

    /**
     * Result of a token bucket operation.
     */
    public record TokenBucketResult(
            boolean allowed,
            long remainingTokens,
            long resetTimeMs,
            String error
    ) {
        public static TokenBucketResult error(String message) {
            return new TokenBucketResult(false, 0, 0, message);
        }

        public boolean hasError() {
            return error != null;
        }
    }
}

