package com.bharath.systemdesign.webcrawler.domain;
import java.time.Instant;
import java.util.List;
public record CrawlResult(String requestedUrl, String finalUrl, String parentUrl, int depth, int statusCode,
        String contentType, String title, List<String> extractedLinks, List<String> imageUrls, int attemptCount,
        long fetchLatencyMillis, Instant crawledAt, CrawlErrorCode errorCode, String errorMessage) {
    public CrawlResult { extractedLinks = List.copyOf(extractedLinks); imageUrls = List.copyOf(imageUrls); }
}
