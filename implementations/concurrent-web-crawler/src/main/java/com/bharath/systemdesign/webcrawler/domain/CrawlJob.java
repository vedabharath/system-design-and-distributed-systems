package com.bharath.systemdesign.webcrawler.domain;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.*;

public final class CrawlJob {
    private final UUID jobId; private final CrawlRequest request; private final Instant createdAt = Instant.now();
    private final AtomicReference<CrawlStatus> status = new AtomicReference<>(CrawlStatus.QUEUED);
    private final AtomicReference<Instant> startedAt = new AtomicReference<>(), completedAt = new AtomicReference<>();
    private final AtomicInteger scheduled = new AtomicInteger(), completed = new AtomicInteger(), failed = new AtomicInteger(), skipped = new AtomicInteger(), retries = new AtomicInteger();
    private final AtomicBoolean cancellation = new AtomicBoolean();
    private final AtomicReference<PartialCompletionReason> partialReason = new AtomicReference<>();
    private final AtomicReference<String> fatalError = new AtomicReference<>();
    public CrawlJob(UUID jobId, CrawlRequest request) { this.jobId = jobId; this.request = request; }
    public UUID jobId() { return jobId; } public CrawlRequest request() { return request; } public Instant createdAt() { return createdAt; }
    public AtomicReference<CrawlStatus> statusRef() { return status; } public CrawlStatus status() { return status.get(); }
    public Instant startedAt() { return startedAt.get(); } public Instant completedAt() { return completedAt.get(); }
    public int scheduled() { return scheduled.get(); } public int completed() { return completed.get(); } public int failed() { return failed.get(); }
    public int skipped() { return skipped.get(); } public int retries() { return retries.get(); } public boolean cancellationRequested() { return cancellation.get(); }
    public PartialCompletionReason partialReason() { return partialReason.get(); } public String fatalError() { return fatalError.get(); }
    public void start() { if (status.compareAndSet(CrawlStatus.QUEUED, CrawlStatus.RUNNING)) startedAt.compareAndSet(null, Instant.now()); }
    public void scheduledOne() { scheduled.incrementAndGet(); } public void completedOne() { completed.incrementAndGet(); }
    public void failedOne() { failed.incrementAndGet(); markPartial(PartialCompletionReason.PAGE_FAILURES); }
    public void skippedOne() { skipped.incrementAndGet(); } public void retriedOne() { retries.incrementAndGet(); }
    public void markPartial(PartialCompletionReason reason) { partialReason.compareAndSet(null, reason); }
    public boolean cancel() { cancellation.set(true); status.set(CrawlStatus.CANCELLED); completedAt.compareAndSet(null, Instant.now()); return true; }
    public void complete(CrawlStatus finalStatus) { if (status.compareAndSet(CrawlStatus.RUNNING, finalStatus)) completedAt.compareAndSet(null, Instant.now()); }
    public void failFatal(String message) { fatalError.set(message); if (status.getAndSet(CrawlStatus.FAILED) != CrawlStatus.CANCELLED) completedAt.compareAndSet(null, Instant.now()); else status.set(CrawlStatus.CANCELLED); }
}
