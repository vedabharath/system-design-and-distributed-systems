package com.systemdesign.blobupload.loadtest;

import com.systemdesign.blobupload.model.BatchUploadResponse;
import com.systemdesign.blobupload.service.NotificationUploadService;
import com.systemdesign.blobupload.service.OrderUploadService;
import com.systemdesign.blobupload.service.PaymentUploadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Load Test Runner
 * 
 * Simulates batch upload of 1000 files across all three services.
 * Run with: --spring.profiles.active=loadtest
 * Or enable with: loadtest.enabled=true
 * 
 * This helps validate:
 * - System throughput under load
 * - Azure Storage performance limits
 * - Connection pool sizing
 * - Retry mechanism effectiveness
 */
@Component
@ConditionalOnProperty(name = "loadtest.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class LoadTestRunner implements CommandLineRunner {

    private final OrderUploadService orderUploadService;
    private final PaymentUploadService paymentUploadService;
    private final NotificationUploadService notificationUploadService;

    @Override
    public void run(String... args) throws Exception {
        log.info("===========================================");
        log.info("Starting Load Test - 1000 Files Per Service");
        log.info("===========================================");

        Instant overallStart = Instant.now();
        int filesPerService = 333; // ~1000 total (333 * 3 = 999)

        ExecutorService executor = Executors.newFixedThreadPool(3);

        try {
            // Run all three services in parallel
            CompletableFuture<BatchUploadResponse> ordersFuture = CompletableFuture.supplyAsync(
                    () -> runServiceLoadTest("Orders", filesPerService, 
                            () -> orderUploadService.uploadBatchSampleFiles(filesPerService)), 
                    executor);

            CompletableFuture<BatchUploadResponse> paymentsFuture = CompletableFuture.supplyAsync(
                    () -> runServiceLoadTest("Payments", filesPerService,
                            () -> paymentUploadService.uploadBatchSampleFiles(filesPerService)),
                    executor);

            CompletableFuture<BatchUploadResponse> notificationsFuture = CompletableFuture.supplyAsync(
                    () -> runServiceLoadTest("Notifications", filesPerService,
                            () -> notificationUploadService.uploadBatchSampleFiles(filesPerService)),
                    executor);

            // Wait for all to complete
            CompletableFuture.allOf(ordersFuture, paymentsFuture, notificationsFuture).join();

            // Get results
            BatchUploadResponse ordersResult = ordersFuture.get();
            BatchUploadResponse paymentsResult = paymentsFuture.get();
            BatchUploadResponse notificationsResult = notificationsFuture.get();

            // Calculate totals
            Duration overallDuration = Duration.between(overallStart, Instant.now());
            int totalFiles = filesPerService * 3;
            int totalSuccess = ordersResult.getSuccessCount() + 
                              paymentsResult.getSuccessCount() + 
                              notificationsResult.getSuccessCount();
            int totalFailed = totalFiles - totalSuccess;

            // Print summary
            log.info("");
            log.info("===========================================");
            log.info("LOAD TEST SUMMARY");
            log.info("===========================================");
            log.info("Total Files: {}", totalFiles);
            log.info("Successful: {} ({:.1f}%)", totalSuccess, (totalSuccess * 100.0 / totalFiles));
            log.info("Failed: {} ({:.1f}%)", totalFailed, (totalFailed * 100.0 / totalFiles));
            log.info("Total Duration: {} seconds", overallDuration.toSeconds());
            log.info("Overall Throughput: {:.2f} files/second", totalSuccess * 1.0 / overallDuration.toSeconds());
            log.info("");
            log.info("Per Service Breakdown:");
            log.info("  Orders:        {} success, {} failed, {:.2f} files/sec", 
                    ordersResult.getSuccessCount(), ordersResult.getFailedCount(), 
                    ordersResult.getAverageFilesPerSecond());
            log.info("  Payments:      {} success, {} failed, {:.2f} files/sec", 
                    paymentsResult.getSuccessCount(), paymentsResult.getFailedCount(), 
                    paymentsResult.getAverageFilesPerSecond());
            log.info("  Notifications: {} success, {} failed, {:.2f} files/sec", 
                    notificationsResult.getSuccessCount(), notificationsResult.getFailedCount(), 
                    notificationsResult.getAverageFilesPerSecond());
            log.info("===========================================");

        } finally {
            executor.shutdown();
        }
    }

    private BatchUploadResponse runServiceLoadTest(String serviceName, int count, 
                                                    java.util.function.Supplier<BatchUploadResponse> uploadTask) {
        log.info("[{}] Starting batch upload of {} files", serviceName, count);
        Instant start = Instant.now();

        BatchUploadResponse result = uploadTask.get();

        Duration duration = Duration.between(start, Instant.now());
        log.info("[{}] Completed - {} success, {} failed in {} seconds", 
                serviceName, result.getSuccessCount(), result.getFailedCount(), duration.toSeconds());

        return result;
    }
}

