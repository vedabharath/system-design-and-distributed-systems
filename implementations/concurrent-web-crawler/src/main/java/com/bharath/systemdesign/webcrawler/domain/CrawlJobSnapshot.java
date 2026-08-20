package com.bharath.systemdesign.webcrawler.domain;
import java.time.Instant;
import java.util.UUID;
public record CrawlJobSnapshot(UUID jobId, CrawlStatus status, int scheduledUrls, int completedUrls, int failedUrls,
        int skippedUrls, int retriedUrls, int queueSize, int delayedRetryCount, int activeWorkers, int inFlightTasks,
        int uniqueUrlsSeen, Instant createdAt, Instant startedAt, Instant completedAt, boolean cancellationRequested,
        PartialCompletionReason partialCompletionReason, String fatalErrorMessage) {}
