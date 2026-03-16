package com.ratelimiter.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response payload for rate limit check.
 * 
 * Provides information about:
 * - Whether the request is allowed
 * - Remaining tokens in the bucket
 * - When tokens will be refilled
 * 
 * Clients can use this information to:
 * - Implement backoff strategies
 * - Display rate limit status to users
 * - Optimize request timing
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RateLimitResponse {

    /**
     * Whether the request is allowed.
     * true = request passes rate limit check
     * false = rate limit exceeded
     */
    private boolean allowed;

    /**
     * Number of tokens remaining in the bucket.
     * When this reaches 0, subsequent requests will be denied.
     */
    private long remainingTokens;

    /**
     * Unix timestamp (milliseconds) when tokens will be refilled.
     * Clients can use this to schedule retries.
     */
    private long resetTime;

    /**
     * Maximum tokens allowed (bucket capacity).
     */
    private int limit;

    /**
     * Time window in seconds.
     */
    private int windowSeconds;

    /**
     * Error message if the check failed due to system error.
     */
    private String error;

    /**
     * Create a successful allowed response.
     */
    public static RateLimitResponse allowed(long remainingTokens, long resetTime, int limit, int windowSeconds) {
        return RateLimitResponse.builder()
                .allowed(true)
                .remainingTokens(remainingTokens)
                .resetTime(resetTime)
                .limit(limit)
                .windowSeconds(windowSeconds)
                .build();
    }

    /**
     * Create a denied response (rate limit exceeded).
     */
    public static RateLimitResponse denied(long remainingTokens, long resetTime, int limit, int windowSeconds) {
        return RateLimitResponse.builder()
                .allowed(false)
                .remainingTokens(remainingTokens)
                .resetTime(resetTime)
                .limit(limit)
                .windowSeconds(windowSeconds)
                .build();
    }

    /**
     * Create an error response.
     */
    public static RateLimitResponse error(String message) {
        return RateLimitResponse.builder()
                .allowed(false)
                .error(message)
                .build();
    }
}

