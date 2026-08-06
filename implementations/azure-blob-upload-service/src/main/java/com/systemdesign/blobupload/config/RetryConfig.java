package com.systemdesign.blobupload.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.retry.backoff.ExponentialBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Retry Configuration with Exponential Backoff
 * 
 * Implements retry logic for handling transient failures when uploading
 * to Azure Blob Storage. Uses exponential backoff to prevent overwhelming
 * the service during outages.
 */
@Configuration
@EnableRetry
public class RetryConfig {

    /**
     * Retry template for blob storage operations
     * 
     * Exponential Backoff Strategy:
     * - Initial interval: 1 second
     * - Multiplier: 2x (doubles each retry)
     * - Max interval: 10 seconds
     * - Max attempts: 3
     * 
     * Example retry sequence:
     * Attempt 1 fails → wait 1s
     * Attempt 2 fails → wait 2s
     * Attempt 3 fails → exception thrown
     */
    @Bean
    public RetryTemplate retryTemplate() {
        RetryTemplate retryTemplate = new RetryTemplate();

        // Exponential backoff configuration
        ExponentialBackOffPolicy backOffPolicy = new ExponentialBackOffPolicy();
        backOffPolicy.setInitialInterval(1000L);     // 1 second
        backOffPolicy.setMultiplier(2.0);            // Double each time
        backOffPolicy.setMaxInterval(10000L);        // Max 10 seconds
        retryTemplate.setBackOffPolicy(backOffPolicy);

        // Retry policy: which exceptions to retry
        Map<Class<? extends Throwable>, Boolean> retryableExceptions = new HashMap<>();
        retryableExceptions.put(com.azure.core.exception.AzureException.class, true);
        retryableExceptions.put(java.io.IOException.class, true);
        retryableExceptions.put(java.net.SocketTimeoutException.class, true);
        retryableExceptions.put(java.net.ConnectException.class, true);

        SimpleRetryPolicy retryPolicy = new SimpleRetryPolicy(3, retryableExceptions);
        retryTemplate.setRetryPolicy(retryPolicy);

        return retryTemplate;
    }

    /**
     * Aggressive retry template for critical uploads
     * Uses more retries and longer backoff for mission-critical files
     */
    @Bean
    public RetryTemplate criticalRetryTemplate() {
        RetryTemplate retryTemplate = new RetryTemplate();

        ExponentialBackOffPolicy backOffPolicy = new ExponentialBackOffPolicy();
        backOffPolicy.setInitialInterval(2000L);     // 2 seconds
        backOffPolicy.setMultiplier(2.0);
        backOffPolicy.setMaxInterval(30000L);        // Max 30 seconds
        retryTemplate.setBackOffPolicy(backOffPolicy);

        Map<Class<? extends Throwable>, Boolean> retryableExceptions = new HashMap<>();
        retryableExceptions.put(Exception.class, true);  // Retry all exceptions

        SimpleRetryPolicy retryPolicy = new SimpleRetryPolicy(5, retryableExceptions);
        retryTemplate.setRetryPolicy(retryPolicy);

        return retryTemplate;
    }
}

