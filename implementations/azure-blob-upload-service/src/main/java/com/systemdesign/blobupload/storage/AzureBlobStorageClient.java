package com.systemdesign.blobupload.storage;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlockBlobItem;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.systemdesign.blobupload.exception.BlobStorageException;
import com.systemdesign.blobupload.model.UploadRequest;
import com.systemdesign.blobupload.model.UploadResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

/**
 * Azure Blob Storage Client Implementation
 * 
 * This class provides a reusable, production-ready implementation for
 * interacting with Azure Blob Storage. It includes:
 * - Synchronous and asynchronous upload methods
 * - Batch upload with parallel processing
 * - Retry mechanism with exponential backoff
 * - Comprehensive metrics and logging
 */
@Component
@Slf4j
public class AzureBlobStorageClient implements BlobStorageClient {

    private final BlobServiceClient blobServiceClient;
    private final RetryTemplate retryTemplate;
    private final Executor uploadTaskExecutor;
    private final MeterRegistry meterRegistry;
    
    // Metrics
    private final Counter uploadSuccessCounter;
    private final Counter uploadFailureCounter;
    private final Timer uploadTimer;

    public AzureBlobStorageClient(BlobServiceClient blobServiceClient,
                                   RetryTemplate retryTemplate,
                                   Executor uploadTaskExecutor,
                                   MeterRegistry meterRegistry) {
        this.blobServiceClient = blobServiceClient;
        this.retryTemplate = retryTemplate;
        this.uploadTaskExecutor = uploadTaskExecutor;
        this.meterRegistry = meterRegistry;
        
        // Initialize metrics
        this.uploadSuccessCounter = Counter.builder("blob.upload.success")
                .description("Number of successful blob uploads")
                .register(meterRegistry);
        
        this.uploadFailureCounter = Counter.builder("blob.upload.failure")
                .description("Number of failed blob uploads")
                .register(meterRegistry);
        
        this.uploadTimer = Timer.builder("blob.upload.duration")
                .description("Time taken to upload blobs")
                .register(meterRegistry);
    }

    @Override
    public UploadResponse upload(String containerName, byte[] data, String contentType, String blobName) {
        String uploadId = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();
        
        log.info("Starting upload - Container: {}, Blob: {}, Size: {} bytes, UploadId: {}", 
                containerName, blobName, data.length, uploadId);

        try {
            return retryTemplate.execute(context -> {
                if (context.getRetryCount() > 0) {
                    log.warn("Retry attempt {} for blob: {}", context.getRetryCount(), blobName);
                    meterRegistry.counter("blob.upload.retry", 
                            "container", containerName).increment();
                }
                
                return uploadTimer.record(() -> {
                    try {
                        // Ensure container exists
                        ensureContainerExists(containerName);
                        
                        // Get blob client
                        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
                        BlobClient blobClient = containerClient.getBlobClient(blobName);
                        
                        // Set HTTP headers
                        BlobHttpHeaders headers = new BlobHttpHeaders()
                                .setContentType(contentType);
                        
                        // Upload options for better control
                        BlobParallelUploadOptions uploadOptions = new BlobParallelUploadOptions(
                                new ByteArrayInputStream(data), data.length)
                                .setHeaders(headers);
                        
                        // Perform upload
                        BlockBlobItem blockBlobItem = blobClient.uploadWithResponse(uploadOptions, null, null)
                                .getValue();
                        
                        long duration = System.currentTimeMillis() - startTime;
                        uploadSuccessCounter.increment();
                        
                        // Record size metric
                        meterRegistry.counter("blob.upload.bytes", 
                                "container", containerName).increment(data.length);
                        
                        log.info("Upload successful - UploadId: {}, Duration: {}ms, ContentMD5: {}", 
                                uploadId, duration, 
                                blockBlobItem.getContentMd5() != null ? 
                                        Base64.getEncoder().encodeToString(blockBlobItem.getContentMd5()) : "N/A");
                        
                        return UploadResponse.success(
                                uploadId,
                                blobClient.getBlobUrl(),
                                blobName,
                                containerName,
                                data.length,
                                contentType,
                                blockBlobItem.getContentMd5() != null ? 
                                        Base64.getEncoder().encodeToString(blockBlobItem.getContentMd5()) : null,
                                duration
                        );
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });
            });
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            uploadFailureCounter.increment();
            
            log.error("Upload failed - UploadId: {}, Container: {}, Blob: {}, Error: {}", 
                    uploadId, containerName, blobName, e.getMessage(), e);
            
            return UploadResponse.failure(uploadId, e.getMessage());
        }
    }

    @Override
    @Async("uploadTaskExecutor")
    public CompletableFuture<UploadResponse> uploadAsync(String containerName, byte[] data, 
                                                          String contentType, String blobName) {
        return CompletableFuture.supplyAsync(() -> 
                upload(containerName, data, contentType, blobName), uploadTaskExecutor);
    }

    @Override
    public UploadResponse upload(String containerName, UploadRequest request) {
        String blobName = request.getOriginalFilename() != null ? 
                request.getOriginalFilename() : UUID.randomUUID().toString();
        
        // Add metadata if provided
        UploadResponse response = upload(containerName, request.getData(), 
                request.getContentType(), blobName);
        
        // Set metadata on blob if upload was successful and metadata is provided
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS 
                && request.getMetadata() != null 
                && !request.getMetadata().isEmpty()) {
            try {
                BlobClient blobClient = blobServiceClient
                        .getBlobContainerClient(containerName)
                        .getBlobClient(blobName);
                blobClient.setMetadata(request.getMetadata());
                log.debug("Metadata set for blob: {}", blobName);
            } catch (Exception e) {
                log.warn("Failed to set metadata for blob: {}, Error: {}", blobName, e.getMessage());
            }
        }
        
        return response;
    }

    @Override
    public List<UploadResponse> uploadBatch(String containerName, List<UploadRequest> requests) {
        log.info("Starting batch upload - Container: {}, Files: {}", containerName, requests.size());
        long startTime = System.currentTimeMillis();
        
        List<UploadResponse> responses = requests.stream()
                .map(request -> upload(containerName, request))
                .collect(Collectors.toList());
        
        long duration = System.currentTimeMillis() - startTime;
        long successCount = responses.stream()
                .filter(r -> r.getStatus() == UploadResponse.UploadStatus.SUCCESS)
                .count();
        
        log.info("Batch upload completed - Total: {}, Success: {}, Failed: {}, Duration: {}ms",
                requests.size(), successCount, requests.size() - successCount, duration);
        
        return responses;
    }

    @Override
    public CompletableFuture<List<UploadResponse>> uploadBatchAsync(String containerName, 
                                                                     List<UploadRequest> requests,
                                                                     int parallelism) {
        log.info("Starting async batch upload - Container: {}, Files: {}, Parallelism: {}", 
                containerName, requests.size(), parallelism);
        
        // Split into chunks for parallel processing
        List<List<UploadRequest>> chunks = partitionList(requests, parallelism);
        
        List<CompletableFuture<List<UploadResponse>>> futures = chunks.stream()
                .map(chunk -> CompletableFuture.supplyAsync(() -> 
                        chunk.stream()
                                .map(req -> upload(containerName, req))
                                .collect(Collectors.toList()),
                        uploadTaskExecutor))
                .collect(Collectors.toList());
        
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenApply(v -> futures.stream()
                        .map(CompletableFuture::join)
                        .flatMap(List::stream)
                        .collect(Collectors.toList()));
    }

    @Override
    public boolean exists(String containerName, String blobName) {
        try {
            BlobClient blobClient = blobServiceClient
                    .getBlobContainerClient(containerName)
                    .getBlobClient(blobName);
            return blobClient.exists();
        } catch (Exception e) {
            log.error("Error checking blob existence - Container: {}, Blob: {}", 
                    containerName, blobName, e);
            return false;
        }
    }

    @Override
    public boolean delete(String containerName, String blobName) {
        try {
            BlobClient blobClient = blobServiceClient
                    .getBlobContainerClient(containerName)
                    .getBlobClient(blobName);
            blobClient.delete();
            log.info("Blob deleted - Container: {}, Blob: {}", containerName, blobName);
            return true;
        } catch (Exception e) {
            log.error("Error deleting blob - Container: {}, Blob: {}", containerName, blobName, e);
            return false;
        }
    }

    @Override
    public void ensureContainerExists(String containerName) {
        try {
            BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
            if (!containerClient.exists()) {
                containerClient.create();
                log.info("Container created: {}", containerName);
            }
        } catch (Exception e) {
            // Container might already exist or be created by another thread
            log.debug("Container check/create - {}: {}", containerName, e.getMessage());
        }
    }

    @Override
    public String getBlobUrl(String containerName, String blobName) {
        return blobServiceClient
                .getBlobContainerClient(containerName)
                .getBlobClient(blobName)
                .getBlobUrl();
    }
    
    /**
     * Utility method to partition a list into smaller chunks
     */
    private <T> List<List<T>> partitionList(List<T> list, int partitionSize) {
        List<List<T>> partitions = new ArrayList<>();
        for (int i = 0; i < list.size(); i += partitionSize) {
            partitions.add(list.subList(i, Math.min(i + partitionSize, list.size())));
        }
        return partitions;
    }
}

