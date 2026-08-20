package com.bharath.systemdesign.webcrawler.domain;

import com.bharath.systemdesign.webcrawler.ratelimit.DomainRateLimiter;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public final class CrawlContext {
    public final CrawlJob job;
    public final BlockingQueue<CrawlTask> readyQueue;
    public final DelayQueue<DelayedCrawlTask> delayQueue = new DelayQueue<>();
    public final Set<String> visitedUrls = ConcurrentHashMap.newKeySet();
    public final AtomicInteger pageReservations = new AtomicInteger(), inFlight = new AtomicInteger(), activeWorkers = new AtomicInteger(), scheduling = new AtomicInteger(), outstandingTasks = new AtomicInteger(), delayedOutstanding = new AtomicInteger();
    public final AtomicBoolean completionTriggered = new AtomicBoolean(), acceptingNewUrls = new AtomicBoolean(true), lifecycleOpen = new AtomicBoolean(true);
    public final ExecutorService workerExecutor; public final ExecutorService retryDispatcher; public final DomainRateLimiter rateLimiter;
    public CrawlContext(CrawlJob job, DomainRateLimiter rateLimiter) {
        this.job = job; this.rateLimiter = rateLimiter; this.readyQueue = new ArrayBlockingQueue<>(job.request().queueCapacity());
        this.workerExecutor = Executors.newFixedThreadPool(job.request().workerCount(), Thread.ofPlatform().name("crawl-" + job.jobId() + "-worker-", 0).factory());
        this.retryDispatcher = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("crawl-" + job.jobId() + "-retry", 0).factory());
    }
}
