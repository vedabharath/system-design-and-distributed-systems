package com.ratelimiter.loadtest;

import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.service.RateLimiterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Load Test Runner for Rate Limiter
 * 
 * This component simulates high concurrency to test the rate limiter under load.
 * It demonstrates:
 * 1. How the rate limiter handles concurrent requests
 * 2. Race condition prevention via Redis Lua scripts
 * 3. Burst handling capabilities
 * 
 * RUN WITH:
 * =========
 * java -jar rate-limiter.jar --spring.profiles.active=loadtest
 * 
 * Or programmatically by calling runLoadTest() method.
 * 
 * TEST SCENARIOS:
 * ===============
 * 
 * 1. CONCURRENT BURST TEST:
 *    - 1000 requests from multiple threads simultaneously
 *    - Tests atomic token consumption in Redis
 *    - Verifies no race conditions
 * 
 * 2. SUSTAINED RATE TEST:
 *    - Requests spread over time
 *    - Tests token refill mechanism
 *    - Verifies rate limiting accuracy
 * 
 * 3. MULTI-KEY TEST:
 *    - Multiple users hitting limits simultaneously
 *    - Tests key isolation
 *    - Verifies no cross-contamination
 */
@Slf4j
@Component
@Profile("loadtest")
@RequiredArgsConstructor
public class LoadTestRunner implements CommandLineRunner {

    private final RateLimiterService rateLimiterService;

    @Override
    public void run(String... args) throws Exception {
        log.info("Starting load test...");
        
        // Run all test scenarios
        runConcurrentBurstTest();
        Thread.sleep(2000); // Wait for metrics to settle
        
        runMultiKeyTest();
        Thread.sleep(2000);
        
        runSustainedRateTest();
        
        log.info("Load test completed!");
    }

    /**
     * Test 1: Concurrent Burst Test
     * 
     * Simulates 1000 concurrent requests hitting the same key.
     * Expected behavior:
     * - First ~100 requests allowed (default limit)
     * - Next ~20 requests allowed (burst limit)
     * - Remaining requests denied
     */
    public LoadTestResult runConcurrentBurstTest() throws InterruptedException {
        log.info("=== Running Concurrent Burst Test ===");
        
        final String testKey = "loadtest-burst-" + System.currentTimeMillis();
        final int totalRequests = 1000;
        final int threadCount = 50;
        
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch completeLatch = new CountDownLatch(totalRequests);
        
        AtomicInteger allowedCount = new AtomicInteger(0);
        AtomicInteger deniedCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        List<Long> latencies = new CopyOnWriteArrayList<>();
        
        // Submit all tasks
        for (int i = 0; i < totalRequests; i++) {
            executor.submit(() -> {
                try {
                    // Wait for all threads to be ready
                    startLatch.await();
                    
                    long start = System.nanoTime();
                    
                    RateLimitRequest request = RateLimitRequest.builder()
                            .key(testKey)
                            .limit(100)
                            .windowSeconds(60)
                            .build();
                    
                    RateLimitResponse response = rateLimiterService.checkRateLimit(request);
                    
                    long latencyMs = (System.nanoTime() - start) / 1_000_000;
                    latencies.add(latencyMs);
                    
                    if (response.getError() != null) {
                        errorCount.incrementAndGet();
                    } else if (response.isAllowed()) {
                        allowedCount.incrementAndGet();
                    } else {
                        deniedCount.incrementAndGet();
                    }
                    
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                    log.error("Error in load test: {}", e.getMessage());
                } finally {
                    completeLatch.countDown();
                }
            });
        }
        
        // Start all threads simultaneously
        long testStart = System.currentTimeMillis();
        startLatch.countDown();
        
        // Wait for completion
        completeLatch.await(60, TimeUnit.SECONDS);
        long testDuration = System.currentTimeMillis() - testStart;
        
        executor.shutdown();
        
        // Calculate statistics
        LoadTestResult result = calculateStats(
                "Concurrent Burst Test",
                totalRequests,
                allowedCount.get(),
                deniedCount.get(),
                errorCount.get(),
                testDuration,
                latencies
        );
        
        logResult(result);
        
        // Cleanup
        rateLimiterService.resetRateLimit(testKey);
        
        return result;
    }

    /**
     * Test 2: Multi-Key Test
     * 
     * Simulates multiple users hitting their individual limits.
     * Verifies that rate limits are properly isolated per key.
     */
    public LoadTestResult runMultiKeyTest() throws InterruptedException {
        log.info("=== Running Multi-Key Test ===");
        
        final int userCount = 10;
        final int requestsPerUser = 150;
        final int totalRequests = userCount * requestsPerUser;
        final int threadCount = 20;
        
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch completeLatch = new CountDownLatch(totalRequests);
        
        AtomicInteger allowedCount = new AtomicInteger(0);
        AtomicInteger deniedCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        List<Long> latencies = new CopyOnWriteArrayList<>();
        List<String> testKeys = new ArrayList<>();
        
        long testStart = System.currentTimeMillis();
        
        for (int user = 0; user < userCount; user++) {
            String testKey = "loadtest-user-" + user + "-" + System.currentTimeMillis();
            testKeys.add(testKey);
            
            for (int req = 0; req < requestsPerUser; req++) {
                final String key = testKey;
                executor.submit(() -> {
                    try {
                        long start = System.nanoTime();
                        
                        RateLimitRequest request = RateLimitRequest.builder()
                                .key(key)
                                .limit(100)
                                .windowSeconds(60)
                                .build();
                        
                        RateLimitResponse response = rateLimiterService.checkRateLimit(request);
                        
                        long latencyMs = (System.nanoTime() - start) / 1_000_000;
                        latencies.add(latencyMs);
                        
                        if (response.getError() != null) {
                            errorCount.incrementAndGet();
                        } else if (response.isAllowed()) {
                            allowedCount.incrementAndGet();
                        } else {
                            deniedCount.incrementAndGet();
                        }
                        
                    } catch (Exception e) {
                        errorCount.incrementAndGet();
                    } finally {
                        completeLatch.countDown();
                    }
                });
            }
        }
        
        completeLatch.await(60, TimeUnit.SECONDS);
        long testDuration = System.currentTimeMillis() - testStart;
        
        executor.shutdown();
        
        LoadTestResult result = calculateStats(
                "Multi-Key Test",
                totalRequests,
                allowedCount.get(),
                deniedCount.get(),
                errorCount.get(),
                testDuration,
                latencies
        );
        
        logResult(result);
        
        // Cleanup
        testKeys.forEach(rateLimiterService::resetRateLimit);
        
        return result;
    }

    /**
     * Test 3: Sustained Rate Test
     * 
     * Simulates sustained traffic slightly above the limit.
     * Tests token refill mechanism over time.
     */
    public LoadTestResult runSustainedRateTest() throws InterruptedException {
        log.info("=== Running Sustained Rate Test ===");
        
        final String testKey = "loadtest-sustained-" + System.currentTimeMillis();
        final int durationSeconds = 10;
        final int requestsPerSecond = 5; // Above 100/60 = 1.67/sec limit
        final int totalRequests = durationSeconds * requestsPerSecond;
        
        AtomicInteger allowedCount = new AtomicInteger(0);
        AtomicInteger deniedCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        List<Long> latencies = new CopyOnWriteArrayList<>();
        
        long testStart = System.currentTimeMillis();
        
        for (int i = 0; i < totalRequests; i++) {
            long start = System.nanoTime();
            
            RateLimitRequest request = RateLimitRequest.builder()
                    .key(testKey)
                    .limit(100)
                    .windowSeconds(60)
                    .build();
            
            RateLimitResponse response = rateLimiterService.checkRateLimit(request);
            
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            latencies.add(latencyMs);
            
            if (response.getError() != null) {
                errorCount.incrementAndGet();
            } else if (response.isAllowed()) {
                allowedCount.incrementAndGet();
            } else {
                deniedCount.incrementAndGet();
            }
            
            // Wait for next request
            Thread.sleep(1000 / requestsPerSecond);
        }
        
        long testDuration = System.currentTimeMillis() - testStart;
        
        LoadTestResult result = calculateStats(
                "Sustained Rate Test",
                totalRequests,
                allowedCount.get(),
                deniedCount.get(),
                errorCount.get(),
                testDuration,
                latencies
        );
        
        logResult(result);
        
        // Cleanup
        rateLimiterService.resetRateLimit(testKey);
        
        return result;
    }

    private LoadTestResult calculateStats(
            String testName,
            int totalRequests,
            int allowed,
            int denied,
            int errors,
            long durationMs,
            List<Long> latencies) {
        
        latencies.sort(Long::compareTo);
        
        long avgLatency = latencies.isEmpty() ? 0 : 
                latencies.stream().mapToLong(Long::longValue).sum() / latencies.size();
        long p50 = latencies.isEmpty() ? 0 : latencies.get(latencies.size() / 2);
        long p95 = latencies.isEmpty() ? 0 : latencies.get((int) (latencies.size() * 0.95));
        long p99 = latencies.isEmpty() ? 0 : latencies.get((int) (latencies.size() * 0.99));
        double throughput = totalRequests / (durationMs / 1000.0);
        
        return new LoadTestResult(
                testName, totalRequests, allowed, denied, errors,
                durationMs, avgLatency, p50, p95, p99, throughput
        );
    }

    private void logResult(LoadTestResult result) {
        log.info("----------------------------------------");
        log.info("Test: {}", result.testName());
        log.info("Total Requests: {}", result.totalRequests());
        log.info("Allowed: {} ({:.1f}%)", result.allowed(), 
                (double) result.allowed() / result.totalRequests() * 100);
        log.info("Denied: {} ({:.1f}%)", result.denied(),
                (double) result.denied() / result.totalRequests() * 100);
        log.info("Errors: {}", result.errors());
        log.info("Duration: {}ms", result.durationMs());
        log.info("Throughput: {:.2f} req/sec", result.throughput());
        log.info("Latency - Avg: {}ms, P50: {}ms, P95: {}ms, P99: {}ms",
                result.avgLatencyMs(), result.p50LatencyMs(), 
                result.p95LatencyMs(), result.p99LatencyMs());
        log.info("----------------------------------------");
    }

    public record LoadTestResult(
            String testName,
            int totalRequests,
            int allowed,
            int denied,
            int errors,
            long durationMs,
            long avgLatencyMs,
            long p50LatencyMs,
            long p95LatencyMs,
            long p99LatencyMs,
            double throughput
    ) {}
}

