package com.ratelimiter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Rate Limiter Service Application
 * 
 * A production-grade distributed rate limiting service using Redis and Token Bucket algorithm.
 * 
 * Key Features:
 * - Token Bucket algorithm for smooth rate limiting
 * - Redis for distributed token storage across multiple instances
 * - Lua scripts for atomic operations preventing race conditions
 * - Local burst cache for handling traffic spikes
 * - Micrometer metrics for observability
 * 
 * Architecture:
 * - This service can be deployed behind an API Gateway or load balancer
 * - Multiple instances share state via Redis, ensuring consistent rate limiting
 * - Local cache provides fast burst handling without Redis round-trips
 */
@SpringBootApplication
public class RateLimiterApplication {

    public static void main(String[] args) {
        SpringApplication.run(RateLimiterApplication.class, args);
    }
}

