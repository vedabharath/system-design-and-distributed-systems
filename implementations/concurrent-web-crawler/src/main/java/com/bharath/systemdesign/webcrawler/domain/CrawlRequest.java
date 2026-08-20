package com.bharath.systemdesign.webcrawler.domain;

import jakarta.validation.constraints.*;
import java.util.List;

public record CrawlRequest(
        @NotEmpty List<@NotBlank String> seedUrls,
        @Min(0) int maxDepth,
        @Min(1) int maxPages,
        @Min(1) int workerCount,
        @NotEmpty List<@NotBlank String> allowedDomains,
        boolean extractImages,
        boolean followRedirects,
        @Min(1) int requestTimeoutSeconds,
        @Min(0) int maxRetries,
        @Min(1) int queueCapacity,
        @DecimalMin("0.01") double requestsPerSecondPerDomain,
        @Min(1) int maxConcurrentRequestsPerDomain,
        @Min(1) long maxResponseBytes,
        @Min(0) long retryInitialDelayMillis,
        @Min(0) long retryMaxDelayMillis,
        boolean retryJitterEnabled) {
    public CrawlRequest {
        seedUrls = seedUrls == null ? null : List.copyOf(seedUrls);
        allowedDomains = allowedDomains == null ? null : List.copyOf(allowedDomains);
    }
}
