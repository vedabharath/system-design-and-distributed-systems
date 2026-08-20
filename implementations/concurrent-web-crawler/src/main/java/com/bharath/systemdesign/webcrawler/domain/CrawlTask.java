package com.bharath.systemdesign.webcrawler.domain;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;
public record CrawlTask(UUID jobId, URI uri, URI parentUri, int depth, int attempt, Instant discoveredAt) {}
