package com.bharath.systemdesign.webcrawler.metrics;
import java.util.UUID;
public interface CrawlMetricsCollector { void scheduled(UUID jobId); void fetched(UUID jobId); void failed(UUID jobId); void retried(UUID jobId); long value(UUID jobId, String metric); }
