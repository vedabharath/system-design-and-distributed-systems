package com.ratelimiter.controller;

import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.service.RateLimiterService;
import io.micrometer.core.annotation.Timed;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Rate Limiting
 * 
 * This controller exposes the rate limiting API that can be used by:
 * - API Gateways to check rate limits before forwarding requests
 * - Services to implement client-side rate limiting
 * - Admin tools for rate limit management
 * 
 * API ENDPOINTS:
 * ==============
 * 
 * POST /rate-limit/check
 * - Check if a request should be allowed
 * - Consumes tokens if allowed
 * - Returns remaining tokens and reset time
 * 
 * GET /rate-limit/status/{key}
 * - Get current rate limit status without consuming tokens
 * - Useful for monitoring and debugging
 * 
 * DELETE /rate-limit/reset/{key}
 * - Reset rate limit for a specific key
 * - Admin operation for troubleshooting
 * 
 * INTEGRATION PATTERNS:
 * =====================
 * 
 * 1. API Gateway Integration:
 *    - Gateway calls /rate-limit/check before routing
 *    - If denied, returns 429 Too Many Requests
 *    - Adds rate limit headers to response
 * 
 * 2. Service Mesh Integration:
 *    - Sidecar proxy handles rate limit checks
 *    - Transparent to application code
 * 
 * 3. Application Integration:
 *    - Application calls rate limiter before processing
 *    - Can implement custom backoff strategies
 */
@Slf4j
@RestController
@RequestMapping("/rate-limit")
@RequiredArgsConstructor
public class RateLimiterController {

    private final RateLimiterService rateLimiterService;

    /**
     * Check rate limit and consume tokens if allowed.
     * 
     * This is the primary endpoint for rate limit checking.
     * 
     * @param request Rate limit request with key and optional overrides
     * @return 200 OK with allowed=true, or 429 with allowed=false
     */
    @PostMapping("/check")
    @Timed(value = "rate_limiter.api.check", description = "Rate limit check API")
    public ResponseEntity<RateLimitResponse> checkRateLimit(
            @Valid @RequestBody RateLimitRequest request) {
        
        log.debug("Rate limit check request: {}", request);
        
        RateLimitResponse response = rateLimiterService.checkRateLimit(request);
        
        // Add rate limit headers
        return ResponseEntity
                .status(response.isAllowed() ? HttpStatus.OK : HttpStatus.TOO_MANY_REQUESTS)
                .header("X-RateLimit-Limit", String.valueOf(response.getLimit()))
                .header("X-RateLimit-Remaining", String.valueOf(response.getRemainingTokens()))
                .header("X-RateLimit-Reset", String.valueOf(response.getResetTime()))
                .body(response);
    }

    /**
     * Get rate limit status for a key without consuming tokens.
     * 
     * Use this for monitoring or displaying rate limit info to users.
     * 
     * @param key Rate limit key
     * @return Current rate limit status
     */
    @GetMapping("/status/{key}")
    @Timed(value = "rate_limiter.api.status", description = "Rate limit status API")
    public ResponseEntity<RateLimitResponse> getRateLimitStatus(@PathVariable String key) {
        log.debug("Rate limit status request for key: {}", key);
        
        RateLimitResponse response = rateLimiterService.getRateLimitStatus(key);
        
        return ResponseEntity.ok()
                .header("X-RateLimit-Limit", String.valueOf(response.getLimit()))
                .header("X-RateLimit-Remaining", String.valueOf(response.getRemainingTokens()))
                .body(response);
    }

    /**
     * Reset rate limit for a specific key.
     * 
     * Admin operation to clear rate limit state.
     * Should be protected in production environments.
     * 
     * @param key Rate limit key to reset
     * @return 204 No Content on success
     */
    @DeleteMapping("/reset/{key}")
    @Timed(value = "rate_limiter.api.reset", description = "Rate limit reset API")
    public ResponseEntity<Void> resetRateLimit(@PathVariable String key) {
        log.info("Rate limit reset request for key: {}", key);
        
        rateLimiterService.resetRateLimit(key);
        
        return ResponseEntity.noContent().build();
    }

    /**
     * Health check endpoint for the rate limiter.
     * 
     * @return 200 OK if service is healthy
     */
    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("Rate Limiter Service is healthy");
    }

    /**
     * Handle validation errors.
     */
    @ExceptionHandler(jakarta.validation.ConstraintViolationException.class)
    public ResponseEntity<RateLimitResponse> handleValidationException(Exception e) {
        log.warn("Validation error: {}", e.getMessage());
        return ResponseEntity
                .badRequest()
                .body(RateLimitResponse.error("Validation error: " + e.getMessage()));
    }
}

