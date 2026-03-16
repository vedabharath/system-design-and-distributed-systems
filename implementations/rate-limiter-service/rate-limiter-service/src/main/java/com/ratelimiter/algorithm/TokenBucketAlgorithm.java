package com.ratelimiter.algorithm;

import com.ratelimiter.model.TokenBucket;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

/**
 * Token Bucket Algorithm Implementation
 * 
 * The Token Bucket algorithm is one of the most commonly used rate limiting algorithms.
 * It's preferred for API rate limiting because:
 * 
 * 1. SMOOTH RATE LIMITING:
 *    - Unlike fixed window, it doesn't cause thundering herd at window boundaries
 *    - Tokens refill gradually, spreading load over time
 * 
 * 2. BURST HANDLING:
 *    - Allows short bursts of traffic up to bucket capacity
 *    - Prevents legitimate burst traffic from being rejected
 *    - Still enforces long-term average rate
 * 
 * 3. INTUITIVE MENTAL MODEL:
 *    - Easy to understand: tokens = requests you can make
 *    - Clear feedback: remaining tokens = remaining quota
 * 
 * Algorithm Steps:
 * 1. Calculate time elapsed since last refill
 * 2. Add tokens based on elapsed time (tokens += elapsed * rate)
 * 3. Cap tokens at max capacity (prevent overflow)
 * 4. Try to consume tokens for the request
 * 5. Return result: allowed/denied + remaining tokens
 * 
 * Token Math:
 * - Refill Rate = maxTokens / windowSeconds
 * - Tokens to Add = elapsedSeconds * refillRate
 * - New Tokens = min(currentTokens + tokensToAdd, maxTokens)
 * 
 * Example (100 requests/minute):
 * - Refill Rate = 100 / 60 = 1.67 tokens/second
 * - After 10 seconds idle: 10 * 1.67 = 16.7 tokens refilled
 */
@Component
public class TokenBucketAlgorithm {

    /**
     * Result of a token bucket operation.
     */
    @Data
    @Builder
    @AllArgsConstructor
    public static class TokenBucketResult {
        private boolean allowed;
        private double remainingTokens;
        private long resetTimeMillis;
        private TokenBucket updatedBucket;
    }

    /**
     * Try to consume tokens from the bucket.
     * 
     * This method:
     * 1. Refills tokens based on elapsed time
     * 2. Attempts to consume the requested tokens
     * 3. Returns whether the request is allowed
     * 
     * @param bucket Current bucket state
     * @param tokensToConsume Number of tokens to consume
     * @param maxTokens Maximum bucket capacity
     * @param windowSeconds Time window for refill
     * @param currentTimeMillis Current timestamp
     * @return Result containing allow/deny decision and updated state
     */
    public TokenBucketResult tryConsume(
            TokenBucket bucket,
            int tokensToConsume,
            int maxTokens,
            int windowSeconds,
            long currentTimeMillis) {

        // Step 1: Calculate elapsed time since last refill
        long elapsedMillis = currentTimeMillis - bucket.getLastRefillTimestamp();
        double elapsedSeconds = elapsedMillis / 1000.0;

        // Step 2: Calculate refill rate (tokens per second)
        // This spreads the allowed requests evenly across the window
        double refillRate = (double) maxTokens / windowSeconds;

        // Step 3: Calculate tokens to add based on elapsed time
        // More time elapsed = more tokens refilled
        double tokensToAdd = elapsedSeconds * refillRate;

        // Step 4: Calculate new token count (capped at max capacity)
        // We use Math.min to prevent bucket overflow
        double newTokens = Math.min(bucket.getTokens() + tokensToAdd, maxTokens);

        // Step 5: Check if we have enough tokens
        boolean allowed = newTokens >= tokensToConsume;

        // Step 6: Consume tokens if allowed
        if (allowed) {
            newTokens -= tokensToConsume;
        }

        // Step 7: Calculate reset time
        // This tells the client when they'll have tokens again
        long resetTimeMillis = calculateResetTime(
                newTokens, maxTokens, windowSeconds, currentTimeMillis);

        // Step 8: Create updated bucket state
        TokenBucket updatedBucket = TokenBucket.builder()
                .tokens(newTokens)
                .lastRefillTimestamp(currentTimeMillis)
                .maxTokens(maxTokens)
                .build();

        return TokenBucketResult.builder()
                .allowed(allowed)
                .remainingTokens(newTokens)
                .resetTimeMillis(resetTimeMillis)
                .updatedBucket(updatedBucket)
                .build();
    }

    /**
     * Calculate when the bucket will be full again.
     * 
     * This helps clients know when to retry after being rate limited.
     * 
     * @param currentTokens Current token count
     * @param maxTokens Maximum tokens
     * @param windowSeconds Time window
     * @param currentTimeMillis Current time
     * @return Unix timestamp when bucket will be full
     */
    private long calculateResetTime(
            double currentTokens,
            int maxTokens,
            int windowSeconds,
            long currentTimeMillis) {

        if (currentTokens >= maxTokens) {
            return currentTimeMillis;
        }

        // Calculate how long until bucket is full
        double tokensNeeded = maxTokens - currentTokens;
        double refillRate = (double) maxTokens / windowSeconds;
        double secondsUntilFull = tokensNeeded / refillRate;

        return currentTimeMillis + (long) (secondsUntilFull * 1000);
    }

    /**
     * Create a new full bucket for a first-time key.
     */
    public TokenBucket createNewBucket(int maxTokens) {
        return TokenBucket.createFull(maxTokens);
    }
}

