package com.bharath.systemdesign.webcrawler.domain;
import java.util.UUID;
public record CrawlSubmissionResponse(UUID jobId, CrawlStatus status, String statusUrl, String resultsUrl) {}
