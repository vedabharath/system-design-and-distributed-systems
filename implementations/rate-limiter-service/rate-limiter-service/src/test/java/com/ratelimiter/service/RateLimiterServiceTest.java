package com.ratelimiter.service;

import com.ratelimiter.config.RateLimitConfig;
import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.redis.LocalBurstCache;
import com.ratelimiter.repository.RedisRateLimiterRepository;
import com.ratelimiter.repository.RedisRateLimiterRepository.TokenBucketResult;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for RateLimiterService
 * 
 * These tests verify:
 * 1. Integration between Redis repository and burst cache
 * 2. Fallback behavior when Redis denies
 * 3. Error handling
 * 4. Configuration defaults
 */
@ExtendWith(MockitoExtension.class)
class RateLimiterServiceTest {

    @Mock
    private RedisRateLimiterRepository redisRepository;

    @Mock
    private LocalBurstCache burstCache;

    private RateLimitConfig config;
    private RateLimiterService service;

    @BeforeEach
    void setUp() {
        config = new RateLimitConfig();
        config.setDefaultLimit(100);
        config.setWindowSeconds(60);
        config.setBurstLimit(20);
        config.setBurstCacheEnabled(true);

        service = new RateLimiterService(
                redisRepository,
                burstCache,
                config,
                new SimpleMeterRegistry()
        );
    }

    @Nested
    @DisplayName("Rate Limit Check Tests")
    class RateLimitCheckTests {

        @Test
        @DisplayName("Should allow request when Redis allows")
        void shouldAllowWhenRedisAllows() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .build();

            when(redisRepository.checkRateLimit(anyString(), anyInt(), anyInt(), anyInt()))
                    .thenReturn(new TokenBucketResult(true, 50, System.currentTimeMillis() + 30000, null));

            RateLimitResponse response = service.checkRateLimit(request);

            assertTrue(response.isAllowed());
            assertEquals(50, response.getRemainingTokens());
            verify(burstCache, never()).tryConsumeBurstToken(anyString());
        }

        @Test
        @DisplayName("Should check burst cache when Redis denies")
        void shouldCheckBurstCacheWhenRedisDenies() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .build();

            when(redisRepository.checkRateLimit(anyString(), anyInt(), anyInt(), anyInt()))
                    .thenReturn(new TokenBucketResult(false, 0, System.currentTimeMillis() + 30000, null));
            when(burstCache.tryConsumeBurstToken("user123")).thenReturn(true);

            RateLimitResponse response = service.checkRateLimit(request);

            assertTrue(response.isAllowed());
            verify(burstCache).tryConsumeBurstToken("user123");
        }

        @Test
        @DisplayName("Should deny when both Redis and burst cache deny")
        void shouldDenyWhenBothDeny() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .build();

            when(redisRepository.checkRateLimit(anyString(), anyInt(), anyInt(), anyInt()))
                    .thenReturn(new TokenBucketResult(false, 0, System.currentTimeMillis() + 30000, null));
            when(burstCache.tryConsumeBurstToken("user123")).thenReturn(false);

            RateLimitResponse response = service.checkRateLimit(request);

            assertFalse(response.isAllowed());
            assertEquals(0, response.getRemainingTokens());
        }

        @Test
        @DisplayName("Should use request overrides when provided")
        void shouldUseRequestOverrides() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .limit(200)
                    .windowSeconds(120)
                    .build();

            when(redisRepository.checkRateLimit("user123", 200, 120, 1))
                    .thenReturn(new TokenBucketResult(true, 199, System.currentTimeMillis(), null));

            RateLimitResponse response = service.checkRateLimit(request);

            assertTrue(response.isAllowed());
            assertEquals(200, response.getLimit());
            assertEquals(120, response.getWindowSeconds());
            verify(redisRepository).checkRateLimit("user123", 200, 120, 1);
        }

        @Test
        @DisplayName("Should use defaults when request overrides not provided")
        void shouldUseDefaults() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .build();

            when(redisRepository.checkRateLimit("user123", 100, 60, 1))
                    .thenReturn(new TokenBucketResult(true, 99, System.currentTimeMillis(), null));

            RateLimitResponse response = service.checkRateLimit(request);

            verify(redisRepository).checkRateLimit("user123", 100, 60, 1);
        }
    }

    @Nested
    @DisplayName("Error Handling Tests")
    class ErrorHandlingTests {

        @Test
        @DisplayName("Should fail open when Redis returns error")
        void shouldFailOpenOnRedisError() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .build();

            when(redisRepository.checkRateLimit(anyString(), anyInt(), anyInt(), anyInt()))
                    .thenReturn(TokenBucketResult.error("Connection refused"));

            RateLimitResponse response = service.checkRateLimit(request);

            // Fail open - allow the request
            assertTrue(response.isAllowed());
        }

        @Test
        @DisplayName("Should fail open when unexpected exception occurs")
        void shouldFailOpenOnException() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .build();

            when(redisRepository.checkRateLimit(anyString(), anyInt(), anyInt(), anyInt()))
                    .thenThrow(new RuntimeException("Unexpected error"));

            RateLimitResponse response = service.checkRateLimit(request);

            // Fail open - allow the request
            assertTrue(response.isAllowed());
        }
    }

    @Nested
    @DisplayName("Reset and Status Tests")
    class ResetAndStatusTests {

        @Test
        @DisplayName("Should reset both Redis and burst cache")
        void shouldResetBothStores() {
            service.resetRateLimit("user123");

            verify(redisRepository).resetRateLimit("user123");
            verify(burstCache).resetBurstTokens("user123");
        }

        @Test
        @DisplayName("Should return default status for new key")
        void shouldReturnDefaultForNewKey() {
            when(redisRepository.getCurrentTokens("user123")).thenReturn(null);

            RateLimitResponse response = service.getRateLimitStatus("user123");

            assertTrue(response.isAllowed());
            assertEquals(100, response.getRemainingTokens());
        }

        @Test
        @DisplayName("Should return current status for existing key")
        void shouldReturnCurrentStatus() {
            when(redisRepository.getCurrentTokens("user123")).thenReturn(42L);
            when(burstCache.getRemainingBurstTokens("user123")).thenReturn(10);

            RateLimitResponse response = service.getRateLimitStatus("user123");

            assertTrue(response.isAllowed());
            assertEquals(52, response.getRemainingTokens()); // 42 + 10
        }
    }

    @Nested
    @DisplayName("Custom Token Consumption Tests")
    class CustomTokenConsumptionTests {

        @Test
        @DisplayName("Should consume custom number of tokens")
        void shouldConsumeCustomTokens() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .key("user123")
                    .tokensToConsume(5)
                    .build();

            when(redisRepository.checkRateLimit("user123", 100, 60, 5))
                    .thenReturn(new TokenBucketResult(true, 95, System.currentTimeMillis(), null));

            RateLimitResponse response = service.checkRateLimit(request);

            assertTrue(response.isAllowed());
            verify(redisRepository).checkRateLimit("user123", 100, 60, 5);
        }
    }
}

