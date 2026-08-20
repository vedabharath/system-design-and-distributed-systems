package com.ratelimiter.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for rate limit check.
 * 
 * Clients can optionally override default limits per request.
 * This allows different rate limits for different API keys or user tiers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitRequest {

    /**
     * Unique identifier for rate limiting.
     * Can be: API key, user ID, IP address, or any unique identifier.
     */
    @NotBlank(message = "Key is required")
    private String key;

    /**
     * Maximum number of requests allowed in the window.
     * If null, uses the default limit from configuration.
     */
    @Min(value = 1, message = "Limit must be at least 1")
    private Integer limit;

    /**
     * Time window in seconds.
     * If null, uses the default window from configuration.
     */
    @Min(value = 1, message = "Window must be at least 1 second")
    private Integer windowSeconds;

    /**
     * Number of tokens to consume for this request.
     * Defaults to 1. Can be higher for expensive operations.
     */
    @Min(value = 1, message = "Tokens to consume must be at least 1")
    @Builder.Default
    private Integer tokensToConsume = 1;
}

