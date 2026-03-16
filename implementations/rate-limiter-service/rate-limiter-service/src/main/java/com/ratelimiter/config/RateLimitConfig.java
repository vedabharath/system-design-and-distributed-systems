package com.ratelimiter.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Configuration properties for rate limiting.
 * 
 * These values define the default behavior of the rate limiter:
 * - defaultLimit: Maximum requests allowed in a time window
 * - windowSeconds: Duration of the time window
 * - burstLimit: Additional tokens for handling traffic spikes
 * 
 * Token Bucket Math:
 * - Refill Rate = defaultLimit / windowSeconds tokens per second
 * - For 100 tokens / 60 seconds = ~1.67 tokens/second
 * - Bucket can hold up to (defaultLimit + burstLimit) tokens
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "rate-limit")
@Validated
public class RateLimitConfig {

    /**
     * Default number of tokens (requests) allowed per window.
     * This is the sustained rate that clients can maintain.
     */
    @Min(1)
    private int defaultLimit = 100;

    /**
     * Time window in seconds for token refill.
     * Tokens are refilled gradually over this period.
     */
    @Min(1)
    private int windowSeconds = 60;

    /**
     * Burst limit - extra tokens for handling traffic spikes.
     * Allows clients to temporarily exceed the sustained rate.
     * Stored in local cache for fast access without Redis round-trips.
     */
    @Min(0)
    private int burstLimit = 20;

    /**
     * Redis key prefix for rate limit data.
     * Format: {keyPrefix}{apiKey}
     */
    @NotBlank
    private String keyPrefix = "rate_limit:";

    /**
     * Enable/disable local burst cache.
     * When enabled, burst tokens are served from local memory.
     */
    private boolean burstCacheEnabled = true;

    /**
     * TTL for burst cache entries in seconds.
     * After expiry, burst tokens are recalculated.
     */
    @Min(1)
    private int burstCacheTtlSeconds = 10;

    /**
     * Calculate the token refill rate per second.
     * 
     * @return tokens per second
     */
    public double getRefillRatePerSecond() {
        return (double) defaultLimit / windowSeconds;
    }

    /**
     * Calculate the maximum bucket capacity including burst.
     * 
     * @return maximum tokens that can be stored
     */
    public int getMaxBucketCapacity() {
        return defaultLimit + burstLimit;
    }
}

