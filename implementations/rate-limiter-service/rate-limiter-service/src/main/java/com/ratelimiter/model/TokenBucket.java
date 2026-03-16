package com.ratelimiter.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Token Bucket state stored in Redis.
 * 
 * This represents the state of a single rate limit bucket:
 * - tokens: Current number of available tokens
 * - lastRefillTimestamp: When tokens were last refilled
 * 
 * Token Bucket Algorithm State:
 * - Bucket starts full (tokens = limit)
 * - Each request consumes tokens
 * - Tokens are refilled gradually over time
 * - Refill rate = limit / windowSeconds
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenBucket implements Serializable {

    /**
     * Current number of available tokens.
     * Requests consume tokens; refills add tokens.
     */
    private double tokens;

    /**
     * Unix timestamp (milliseconds) of last token refill.
     * Used to calculate how many tokens to add on next request.
     */
    private long lastRefillTimestamp;

    /**
     * Maximum capacity of the bucket.
     * Tokens cannot exceed this value even after refill.
     */
    private int maxTokens;

    /**
     * Create a new full bucket.
     */
    public static TokenBucket createFull(int maxTokens) {
        return TokenBucket.builder()
                .tokens(maxTokens)
                .lastRefillTimestamp(System.currentTimeMillis())
                .maxTokens(maxTokens)
                .build();
    }
}

