package com.systemdesign.blobupload.service;

import com.systemdesign.blobupload.model.BatchUploadResponse;
import com.systemdesign.blobupload.model.UploadRequest;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.storage.BlobStorageClient;
import com.systemdesign.blobupload.util.BlobNameGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Abstract base class for file upload services
 * 
 * Provides common functionality for all upload services:
 * - Date-based blob naming
 * - Batch upload support
 * - Metrics tracking
 * - Async operations
 */
@Slf4j
public abstract class AbstractFileUploadService implements FileUploadService {

    protected final BlobStorageClient blobStorageClient;
    protected final BlobNameGenerator blobNameGenerator;
    protected final MeterRegistry meterRegistry;

    protected AbstractFileUploadService(BlobStorageClient blobStorageClient,
                                        BlobNameGenerator blobNameGenerator,
                                        MeterRegistry meterRegistry) {
        this.blobStorageClient = blobStorageClient;
        this.blobNameGenerator = blobNameGenerator;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public UploadResponse uploadFile(byte[] data, String contentType, String fileName) {
        String blobName = blobNameGenerator.generate(getServiceName(), getFileExtension());
        
        log.info("Uploading file - Service: {}, Container: {}, BlobName: {}, Size: {} bytes",
                getServiceName(), getContainerName(), blobName, data.length);
        
        UploadResponse response = blobStorageClient.upload(getContainerName(), data, contentType, blobName);
        
        // Record metrics
        meterRegistry.counter("service.upload.total", "service", getServiceName()).increment();
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
            meterRegistry.counter("service.upload.success", "service", getServiceName()).increment();
        } else {
            meterRegistry.counter("service.upload.failure", "service", getServiceName()).increment();
        }
        
        return response;
    }

    @Override
    public CompletableFuture<UploadResponse> uploadFileAsync(byte[] data, String contentType, String fileName) {
        String blobName = blobNameGenerator.generate(getServiceName(), getFileExtension());
        
        log.info("Async uploading file - Service: {}, Container: {}, BlobName: {}",
                getServiceName(), getContainerName(), blobName);
        
        return blobStorageClient.uploadAsync(getContainerName(), data, contentType, blobName);
    }

    @Override
    public BatchUploadResponse uploadBatchSampleFiles(int count) {
        String batchId = java.util.UUID.randomUUID().toString();
        Instant startTime = Instant.now();
        long startMs = System.currentTimeMillis();
        
        log.info("Starting batch upload - Service: {}, BatchId: {}, Count: {}", 
                getServiceName(), batchId, count);
        
        // Generate sample files
        List<UploadRequest> requests = IntStream.range(0, count)
                .mapToObj(i -> createSampleUploadRequest())
                .collect(Collectors.toList());
        
        // Upload in parallel
        CompletableFuture<List<UploadResponse>> futureResults = blobStorageClient
                .uploadBatchAsync(getContainerName(), requests, 10);
        
        List<UploadResponse> results = futureResults.join();
        
        long duration = System.currentTimeMillis() - startMs;
        
        BatchUploadResponse response = BatchUploadResponse.builder()
                .batchId(batchId)
                .totalFiles(count)
                .results(results)
                .startedAt(startTime)
                .completedAt(Instant.now())
                .totalDurationMs(duration)
                .build();
        
        response.calculateStats();
        
        log.info("Batch upload completed - BatchId: {}, Success: {}/{}, Duration: {}ms, Speed: {:.2f} files/sec",
                batchId, response.getSuccessCount(), count, duration, response.getAverageFilesPerSecond());
        
        return response;
    }
    
    /**
     * Create a sample upload request - to be implemented by subclasses
     */
    protected abstract UploadRequest createSampleUploadRequest();
    
    /**
     * Get the file extension for this service (e.g., "json", "csv", "log")
     */
    protected abstract String getFileExtension();
}

