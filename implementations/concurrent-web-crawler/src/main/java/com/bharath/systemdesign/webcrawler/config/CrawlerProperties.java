package com.bharath.systemdesign.webcrawler.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("crawler")
public record CrawlerProperties(Limits limits, Defaults defaults) {
    public record Limits(int maxWorkerCount, int maxDepth, int maxPages, int maxQueueCapacity,
                         int maxRequestTimeoutSeconds, long maxResponseBytes) {}
    public record Defaults(String userAgent, long queueOfferTimeoutMillis, long workerPollMillis) {}
}
