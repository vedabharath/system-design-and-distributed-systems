package com.ratelimiter.algorithm;

import com.ratelimiter.model.TokenBucket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Token Bucket Algorithm
 * 
 * These tests verify:
 * 1. Token consumption logic
 * 2. Token refill calculations
 * 3. Bucket capacity limits
 * 4. Edge cases and boundary conditions
 */
class TokenBucketAlgorithmTest {

    private TokenBucketAlgorithm algorithm;
    
    private static final int MAX_TOKENS = 100;
    private static final int WINDOW_SECONDS = 60;

    @BeforeEach
    void setUp() {
        algorithm = new TokenBucketAlgorithm();
    }

    @Nested
    @DisplayName("Token Consumption Tests")
    class TokenConsumptionTests {

        @Test
        @DisplayName("Should allow request when bucket is full")
        void shouldAllowWhenBucketIsFull() {
            TokenBucket bucket = TokenBucket.createFull(MAX_TOKENS);
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, WINDOW_SECONDS, now);

            assertTrue(result.isAllowed());
            assertEquals(MAX_TOKENS - 1, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should allow request when exactly enough tokens")
        void shouldAllowWhenExactTokens() {
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(5)
                    .lastRefillTimestamp(System.currentTimeMillis())
                    .maxTokens(MAX_TOKENS)
                    .build();
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 5, MAX_TOKENS, WINDOW_SECONDS, now);

            assertTrue(result.isAllowed());
            assertEquals(0, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should deny request when not enough tokens")
        void shouldDenyWhenNotEnoughTokens() {
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(3)
                    .lastRefillTimestamp(System.currentTimeMillis())
                    .maxTokens(MAX_TOKENS)
                    .build();
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 5, MAX_TOKENS, WINDOW_SECONDS, now);

            assertFalse(result.isAllowed());
            // Tokens should not be consumed on denial
            assertEquals(3, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should deny request when bucket is empty")
        void shouldDenyWhenBucketIsEmpty() {
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(0)
                    .lastRefillTimestamp(System.currentTimeMillis())
                    .maxTokens(MAX_TOKENS)
                    .build();
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, WINDOW_SECONDS, now);

            assertFalse(result.isAllowed());
            assertEquals(0, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should consume multiple tokens in single request")
        void shouldConsumeMultipleTokens() {
            TokenBucket bucket = TokenBucket.createFull(MAX_TOKENS);
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 10, MAX_TOKENS, WINDOW_SECONDS, now);

            assertTrue(result.isAllowed());
            assertEquals(90, (int) result.getRemainingTokens());
        }
    }

    @Nested
    @DisplayName("Token Refill Tests")
    class TokenRefillTests {

        @Test
        @DisplayName("Should refill tokens based on elapsed time")
        void shouldRefillTokensOverTime() {
            // Start with empty bucket
            long startTime = System.currentTimeMillis();
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(0)
                    .lastRefillTimestamp(startTime)
                    .maxTokens(MAX_TOKENS)
                    .build();

            // Simulate 30 seconds elapsed (half window)
            // Expected refill: 30 * (100/60) = 50 tokens
            long now = startTime + 30_000;

            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, WINDOW_SECONDS, now);

            assertTrue(result.isAllowed());
            // 50 refilled - 1 consumed = 49
            assertEquals(49, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should cap refill at max capacity")
        void shouldCapRefillAtMaxCapacity() {
            long startTime = System.currentTimeMillis();
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(50)
                    .lastRefillTimestamp(startTime)
                    .maxTokens(MAX_TOKENS)
                    .build();

            // Simulate full window elapsed - should only refill to max
            long now = startTime + 120_000; // 2 minutes

            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, WINDOW_SECONDS, now);

            assertTrue(result.isAllowed());
            // Should be capped at 100, then -1 consumed = 99
            assertEquals(99, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should handle partial second refill")
        void shouldHandlePartialSecondRefill() {
            long startTime = System.currentTimeMillis();
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(0)
                    .lastRefillTimestamp(startTime)
                    .maxTokens(MAX_TOKENS)
                    .build();

            // Simulate 600ms elapsed
            // Expected refill: 0.6 * (100/60) = 1 token
            long now = startTime + 600;

            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, WINDOW_SECONDS, now);

            assertTrue(result.isAllowed());
            assertEquals(0, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should refill correctly with custom window")
        void shouldRefillWithCustomWindow() {
            int customWindow = 10; // 10 second window = 10 tokens/sec
            long startTime = System.currentTimeMillis();
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(0)
                    .lastRefillTimestamp(startTime)
                    .maxTokens(MAX_TOKENS)
                    .build();

            // 2 seconds elapsed = 20 tokens refilled
            long now = startTime + 2000;

            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, customWindow, now);

            assertTrue(result.isAllowed());
            assertEquals(19, (int) result.getRemainingTokens());
        }
    }

    @Nested
    @DisplayName("Reset Time Calculation Tests")
    class ResetTimeTests {

        @Test
        @DisplayName("Should return current time when bucket is full")
        void shouldReturnCurrentTimeWhenFull() {
            TokenBucket bucket = TokenBucket.createFull(MAX_TOKENS);
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 0, MAX_TOKENS, WINDOW_SECONDS, now);

            assertEquals(now, result.getResetTimeMillis());
        }

        @Test
        @DisplayName("Should calculate reset time for partial refill")
        void shouldCalculateResetTimeForPartialRefill() {
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(50)
                    .lastRefillTimestamp(System.currentTimeMillis())
                    .maxTokens(MAX_TOKENS)
                    .build();
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, WINDOW_SECONDS, now);

            // 51 tokens needed to fill, rate = 100/60 tokens/sec
            // Time = 51 / (100/60) = 30.6 seconds
            long expectedResetTime = now + 30_600;
            // Allow some tolerance for timing
            assertTrue(Math.abs(result.getResetTimeMillis() - expectedResetTime) < 1000);
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCaseTests {

        @Test
        @DisplayName("Should handle zero tokens to consume")
        void shouldHandleZeroTokensToConsume() {
            TokenBucket bucket = TokenBucket.createFull(MAX_TOKENS);
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, 0, MAX_TOKENS, WINDOW_SECONDS, now);

            assertTrue(result.isAllowed());
            assertEquals(MAX_TOKENS, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should handle very small window")
        void shouldHandleSmallWindow() {
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(0)
                    .lastRefillTimestamp(System.currentTimeMillis() - 1000)
                    .maxTokens(MAX_TOKENS)
                    .build();
            long now = System.currentTimeMillis();

            // 1 second window = 100 tokens/sec, 1 second elapsed = 100 refilled
            var result = algorithm.tryConsume(bucket, 1, MAX_TOKENS, 1, now);

            assertTrue(result.isAllowed());
            assertEquals(99, (int) result.getRemainingTokens());
        }

        @Test
        @DisplayName("Should handle request for more tokens than max capacity")
        void shouldDenyRequestExceedingCapacity() {
            TokenBucket bucket = TokenBucket.createFull(MAX_TOKENS);
            long now = System.currentTimeMillis();

            var result = algorithm.tryConsume(bucket, MAX_TOKENS + 1, MAX_TOKENS, WINDOW_SECONDS, now);

            assertFalse(result.isAllowed());
        }

        @Test
        @DisplayName("Should create new bucket correctly")
        void shouldCreateNewBucketCorrectly() {
            TokenBucket bucket = algorithm.createNewBucket(50);

            assertEquals(50, (int) bucket.getTokens());
            assertEquals(50, bucket.getMaxTokens());
            assertTrue(bucket.getLastRefillTimestamp() > 0);
        }
    }

    @Nested
    @DisplayName("Concurrent Request Simulation")
    class ConcurrencySimulationTests {

        @Test
        @DisplayName("Should drain bucket correctly with sequential requests")
        void shouldDrainBucketSequentially() {
            TokenBucket bucket = TokenBucket.createFull(10);
            long now = System.currentTimeMillis();

            // Consume all 10 tokens one by one
            for (int i = 0; i < 10; i++) {
                var result = algorithm.tryConsume(bucket, 1, 10, 60, now);
                assertTrue(result.isAllowed(), "Request " + i + " should be allowed");
                bucket = result.getUpdatedBucket();
            }

            // 11th request should be denied
            var result = algorithm.tryConsume(bucket, 1, 10, 60, now);
            assertFalse(result.isAllowed());
        }

        @Test
        @DisplayName("Should allow burst after refill period")
        void shouldAllowBurstAfterRefill() {
            // Start with empty bucket
            long startTime = System.currentTimeMillis();
            TokenBucket bucket = TokenBucket.builder()
                    .tokens(0)
                    .lastRefillTimestamp(startTime)
                    .maxTokens(100)
                    .build();

            // Wait full window - should be back to 100 tokens
            long now = startTime + 60_000;
            
            var result = algorithm.tryConsume(bucket, 50, 100, 60, now);
            assertTrue(result.isAllowed());
            assertEquals(50, (int) result.getRemainingTokens());
        }
    }
}

