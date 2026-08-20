package com.ratelimiter.service;

import com.ratelimiter.config.RateLimitConfig;
import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.redis.LocalBurstCache;
import com.ratelimiter.repository.RedisRateLimiterRepository;
import com.ratelimiter.repository.RedisRateLimiterRepository.TokenBucketResult;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Rate Limiter Service
 * 
 * This is the main service that orchestrates rate limiting.
 * It combines Redis-based global limiting with local burst cache.
 * 
 * RATE LIMITING FLOW:
 * ===================
 * 
 * 1. Request comes in with key (API key, user ID, etc.)
 * 2. Check Redis for global rate limit (atomic via Lua script)
 * 3. If allowed: return success
 * 4. If denied: check local burst cache for overflow tokens
 * 5. If burst available: allow and decrement burst
 * 6. If burst exhausted: deny request
 * 
 * WHY THIS TWO-TIER APPROACH?
 * ===========================
 * 
 * 1. ACCURACY: Redis ensures accurate global limits
 * 2. PERFORMANCE: Local cache handles bursts without Redis calls
 * 3. RESILIENCE: Burst cache provides fallback during Redis issues
 * 
 * CONFIGURATION OPTIONS:
 * ======================
 * 
 * - defaultLimit: Requests per window (e.g., 100)
 * - windowSeconds: Time window (e.g., 60 seconds)
 * - burstLimit: Extra requests for spikes (e.g., 20)
 * 
 * EXAMPLE:
 * ========
 * 
 * Config: 100 requests/minute + 20 burst
 * 
 * - Sustained rate: ~1.67 requests/second (100/60)
 * - Burst capability: Up to 20 extra requests instantly
 * - After burst: Must wait for token refill
 */
@Slf4j
@Service
public class RateLimiterService {

    private final RedisRateLimiterRepository redisRepository;
    private final LocalBurstCache burstCache;
    private final RateLimitConfig config;

    // Metrics
    private final Timer rateLimitTimer;
    private final Counter allowedCounter;
    private final Counter deniedCounter;
    private final Counter burstAllowedCounter;
    private final Counter errorCounter;

    public RateLimiterService(
            RedisRateLimiterRepository redisRepository,
            LocalBurstCache burstCache,
            RateLimitConfig config,
            MeterRegistry meterRegistry) {
        this.redisRepository = redisRepository;
        this.burstCache = burstCache;
        this.config = config;

        // Initialize metrics
        this.rateLimitTimer = Timer.builder("rate_limiter.check.duration")
                .description("Time to check rate limit")
                .register(meterRegistry);

        this.allowedCounter = Counter.builder("rate_limiter.decision")
                .tag("result", "allowed")
                .description("Allowed requests")
                .register(meterRegistry);

        this.deniedCounter = Counter.builder("rate_limiter.decision")
                .tag("result", "denied")
                .description("Denied requests")
                .register(meterRegistry);

        this.burstAllowedCounter = Counter.builder("rate_limiter.decision")
                .tag("result", "burst_allowed")
                .description("Requests allowed by burst cache")
                .register(meterRegistry);

        this.errorCounter = Counter.builder("rate_limiter.decision")
                .tag("result", "error")
                .description("Errors during rate limit check")
                .register(meterRegistry);

        log.info("RateLimiterService initialized with defaultLimit={}, windowSeconds={}, burstLimit={}",
                config.getDefaultLimit(), config.getWindowSeconds(), config.getBurstLimit());
    }

    /**
     * Check if a request should be allowed based on rate limits.
     * 
     * @param request Rate limit request containing key and optional overrides
     * @return Response indicating if request is allowed and remaining tokens
     */
    public RateLimitResponse checkRateLimit(RateLimitRequest request) {
        return rateLimitTimer.record(() -> doCheckRateLimit(request));
    }

    private RateLimitResponse doCheckRateLimit(RateLimitRequest request) {
        String key = request.getKey();
        
        // Use request values or fall back to defaults
        int limit = request.getLimit() != null ? request.getLimit() : config.getDefaultLimit();
        int windowSeconds = request.getWindowSeconds() != null 
                ? request.getWindowSeconds() 
                : config.getWindowSeconds();
        int tokensToConsume = request.getTokensToConsume() != null 
                ? request.getTokensToConsume() 
                : 1;

        log.debug("Checking rate limit for key={}, limit={}, window={}s, consume={}",
                key, limit, windowSeconds, tokensToConsume);

        try {
            // Step 1: Check global rate limit via Redis
            TokenBucketResult result = redisRepository.checkRateLimit(
                    key, limit, windowSeconds, tokensToConsume);

            // Handle Redis errors
            if (result.hasError()) {
                log.error("Redis error for key={}: {}", key, result.error());
                errorCounter.increment();
                // Fail open or closed based on policy
                // Here we fail open to prevent blocking all traffic
                return RateLimitResponse.allowed(limit, System.currentTimeMillis(), limit, windowSeconds);
            }

            // Step 2: If allowed by Redis, return success
            if (result.allowed()) {
                log.debug("Request allowed by Redis for key={}, remaining={}", 
                        key, result.remainingTokens());
                allowedCounter.increment();
                return RateLimitResponse.allowed(
                        result.remainingTokens(),
                        result.resetTimeMs(),
                        limit,
                        windowSeconds
                );
            }

            // Step 3: Redis denied - try burst cache
            if (burstCache.tryConsumeBurstToken(key)) {
                log.debug("Request allowed by burst cache for key={}", key);
                burstAllowedCounter.increment();
                return RateLimitResponse.allowed(
                        0, // No regular tokens left
                        result.resetTimeMs(),
                        limit,
                        windowSeconds
                );
            }

            // Step 4: Both Redis and burst denied - rate limited
            log.debug("Request denied for key={}, resetTime={}", key, result.resetTimeMs());
            deniedCounter.increment();
            return RateLimitResponse.denied(
                    0,
                    result.resetTimeMs(),
                    limit,
                    windowSeconds
            );

        } catch (Exception e) {
            log.error("Unexpected error checking rate limit for key={}: {}", key, e.getMessage(), e);
            errorCounter.increment();
            // Fail open to prevent blocking legitimate traffic
            return RateLimitResponse.allowed(limit, System.currentTimeMillis(), limit, windowSeconds);
        }
    }

    /**
     * Reset rate limit for a specific key.
     * Clears both Redis state and burst cache.
     */
    public void resetRateLimit(String key) {
        redisRepository.resetRateLimit(key);
        burstCache.resetBurstTokens(key);
        log.info("Rate limit reset for key={}", key);
    }

    /**
     * Get current rate limit status for a key without consuming tokens.
     */
    public RateLimitResponse getRateLimitStatus(String key) {
        Long currentTokens = redisRepository.getCurrentTokens(key);
        Integer burstTokens = burstCache.getRemainingBurstTokens(key);

        if (currentTokens == null) {
            // Key doesn't exist - return default
            return RateLimitResponse.allowed(
                    config.getDefaultLimit(),
                    System.currentTimeMillis(),
                    config.getDefaultLimit(),
                    config.getWindowSeconds()
            );
        }

        long totalRemaining = currentTokens + (burstTokens != null ? burstTokens : 0);
        return RateLimitResponse.allowed(
                totalRemaining,
                System.currentTimeMillis(),
                config.getDefaultLimit(),
                config.getWindowSeconds()
        );
    }
}

