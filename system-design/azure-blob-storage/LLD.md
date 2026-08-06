# Azure Blob Storage File Upload System - Low Level Design

## Overview

This document provides detailed technical specifications for the Azure Blob Storage file upload system implementation.

## Class Diagrams

### Core Classes

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              <<interface>>                                       │
│                            BlobStorageClient                                     │
├─────────────────────────────────────────────────────────────────────────────────┤
│ + upload(container, data, contentType, blobName): UploadResponse                │
│ + uploadAsync(container, data, contentType, blobName): CompletableFuture<>      │
│ + upload(container, request): UploadResponse                                     │
│ + uploadBatch(container, requests): List<UploadResponse>                        │
│ + uploadBatchAsync(container, requests, parallelism): CompletableFuture<>       │
│ + exists(container, blobName): boolean                                          │
│ + delete(container, blobName): boolean                                          │
│ + ensureContainerExists(container): void                                        │
│ + getBlobUrl(container, blobName): String                                       │
└─────────────────────────────────────────────────────────────────────────────────┘
                                        △
                                        │
                                        │ implements
                                        │
┌─────────────────────────────────────────────────────────────────────────────────┐
│                          AzureBlobStorageClient                                  │
├─────────────────────────────────────────────────────────────────────────────────┤
│ - blobServiceClient: BlobServiceClient                                          │
│ - retryTemplate: RetryTemplate                                                  │
│ - uploadTaskExecutor: Executor                                                  │
│ - meterRegistry: MeterRegistry                                                  │
│ - uploadSuccessCounter: Counter                                                 │
│ - uploadFailureCounter: Counter                                                 │
│ - uploadTimer: Timer                                                            │
├─────────────────────────────────────────────────────────────────────────────────┤
│ + upload(...): UploadResponse                                                   │
│ + uploadAsync(...): CompletableFuture<UploadResponse>                          │
│ - partitionList(list, size): List<List<T>>                                     │
└─────────────────────────────────────────────────────────────────────────────────┘
```

### Service Layer

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              <<interface>>                                       │
│                            FileUploadService                                     │
├─────────────────────────────────────────────────────────────────────────────────┤
│ + uploadFile(data, contentType, fileName): UploadResponse                       │
│ + uploadFileAsync(data, contentType, fileName): CompletableFuture<>            │
│ + uploadSampleFile(): UploadResponse                                            │
│ + uploadBatchSampleFiles(count): BatchUploadResponse                            │
│ + getContainerName(): String                                                    │
│ + getServiceName(): String                                                      │
└─────────────────────────────────────────────────────────────────────────────────┘
                                        △
                                        │
┌─────────────────────────────────────────────────────────────────────────────────┐
│                         AbstractFileUploadService                                │
├─────────────────────────────────────────────────────────────────────────────────┤
│ # blobStorageClient: BlobStorageClient                                          │
│ # blobNameGenerator: BlobNameGenerator                                          │
│ # meterRegistry: MeterRegistry                                                  │
├─────────────────────────────────────────────────────────────────────────────────┤
│ + uploadFile(...): UploadResponse                                               │
│ + uploadFileAsync(...): CompletableFuture<UploadResponse>                      │
│ + uploadBatchSampleFiles(count): BatchUploadResponse                            │
│ # createSampleUploadRequest(): UploadRequest  {abstract}                        │
│ # getFileExtension(): String  {abstract}                                        │
└─────────────────────────────────────────────────────────────────────────────────┘
                                        △
                                        │
            ┌───────────────────────────┼───────────────────────────┐
            │                           │                           │
┌───────────┴─────────┐    ┌───────────┴─────────┐    ┌───────────┴─────────┐
│  OrderUploadService │    │ PaymentUploadService│    │NotificationUpload...│
├─────────────────────┤    ├─────────────────────┤    ├─────────────────────┤
│ - objectMapper      │    │ - containerName     │    │ - containerName     │
│ - containerName     │    ├─────────────────────┤    ├─────────────────────┤
├─────────────────────┤    │ + uploadSampleFile()│    │ + uploadSampleFile()│
│ + uploadSampleFile()│    │ + uploadPayments()  │    │ + uploadNotifLog()  │
│ + uploadOrder()     │    │ + uploadDailyReport │    │ + uploadHourlySumm..│
└─────────────────────┘    └─────────────────────┘    └─────────────────────┘
```

## Sequence Diagrams

### Single File Upload Flow

```
┌──────┐          ┌────────────┐          ┌─────────────┐          ┌────────────┐          ┌─────────────┐
│Client│          │ Controller │          │   Service   │          │StorageClient│         │Azure Storage│
└──┬───┘          └─────┬──────┘          └──────┬──────┘          └──────┬─────┘          └──────┬──────┘
   │                    │                        │                        │                       │
   │ POST /upload       │                        │                        │                       │
   │───────────────────>│                        │                        │                       │
   │                    │                        │                        │                       │
   │                    │ uploadSampleFile()     │                        │                       │
   │                    │───────────────────────>│                        │                       │
   │                    │                        │                        │                       │
   │                    │                        │ generateSampleData()   │                       │
   │                    │                        │────────────────────────│                       │
   │                    │                        │                        │                       │
   │                    │                        │ generateBlobName()     │                       │
   │                    │                        │────────────────────────│                       │
   │                    │                        │                        │                       │
   │                    │                        │ upload(container,data) │                       │
   │                    │                        │───────────────────────>│                       │
   │                    │                        │                        │                       │
   │                    │                        │                        │ ensureContainerExists │
   │                    │                        │                        │──────────────────────>│
   │                    │                        │                        │                       │
   │                    │                        │                        │ uploadWithResponse()  │
   │                    │                        │                        │──────────────────────>│
   │                    │                        │                        │                       │
   │                    │                        │                        │<──────────────────────│
   │                    │                        │                        │    BlockBlobItem      │
   │                    │                        │<───────────────────────│                       │
   │                    │                        │    UploadResponse      │                       │
   │                    │<───────────────────────│                        │                       │
   │                    │    UploadResponse      │                        │                       │
   │<───────────────────│                        │                        │                       │
   │   JSON Response    │                        │                        │                       │
   │                    │                        │                        │                       │
```

### Retry Flow on Failure

```
┌─────────────┐          ┌─────────────┐          ┌─────────────┐
│StorageClient│          │RetryTemplate│          │Azure Storage│
└──────┬──────┘          └──────┬──────┘          └──────┬──────┘
       │                        │                        │
       │ retryTemplate.execute()│                        │
       │───────────────────────>│                        │
       │                        │                        │
       │                        │ Attempt 1              │
       │                        │───────────────────────>│
       │                        │                        │
       │                        │<───────────────────────│
       │                        │   SocketTimeoutException
       │                        │                        │
       │                        │ Wait 1 second          │
       │                        │ (backoff)              │
       │                        │                        │
       │                        │ Attempt 2              │
       │                        │───────────────────────>│
       │                        │                        │
       │                        │<───────────────────────│
       │                        │   AzureException       │
       │                        │                        │
       │                        │ Wait 2 seconds         │
       │                        │ (exponential backoff)  │
       │                        │                        │
       │                        │ Attempt 3              │
       │                        │───────────────────────>│
       │                        │                        │
       │                        │<───────────────────────│
       │                        │   Success              │
       │<───────────────────────│                        │
       │   UploadResponse       │                        │
```

### Batch Upload Flow

```
┌──────┐       ┌──────────┐       ┌─────────┐       ┌──────────────┐       ┌───────────────┐
│Client│       │Controller│       │ Service │       │StorageClient │       │ThreadPoolExec │
└──┬───┘       └────┬─────┘       └────┬────┘       └──────┬───────┘       └───────┬───────┘
   │                │                  │                   │                       │
   │ POST batch     │                  │                   │                       │
   │ count=100      │                  │                   │                       │
   │───────────────>│                  │                   │                       │
   │                │                  │                   │                       │
   │                │ uploadBatch(100) │                   │                       │
   │                │─────────────────>│                   │                       │
   │                │                  │                   │                       │
   │                │                  │ generate 100      │                       │
   │                │                  │ UploadRequests    │                       │
   │                │                  │                   │                       │
   │                │                  │ uploadBatchAsync()│                       │
   │                │                  │──────────────────>│                       │
   │                │                  │                   │                       │
   │                │                  │                   │ partition into chunks │
   │                │                  │                   │ of 10                 │
   │                │                  │                   │                       │
   │                │                  │                   │──────────────────────>│
   │                │                  │                   │  submit chunk 1       │
   │                │                  │                   │──────────────────────>│
   │                │                  │                   │  submit chunk 2       │
   │                │                  │                   │  ...                  │
   │                │                  │                   │──────────────────────>│
   │                │                  │                   │  submit chunk 10      │
   │                │                  │                   │                       │
   │                │                  │                   │<──────────────────────│
   │                │                  │                   │  all futures complete │
   │                │                  │<──────────────────│                       │
   │                │                  │ List<UploadResp>  │                       │
   │                │                  │                   │                       │
   │                │<─────────────────│                   │                       │
   │                │ BatchUploadResp  │                   │                       │
   │<───────────────│                  │                   │                       │
   │  JSON Response │                  │                   │                       │
```

## Data Models

### UploadRequest

```java
@Data
@Builder
public class UploadRequest {
    private String serviceName;      // e.g., "orders", "payments"
    private String contentType;      // e.g., "application/json"
    private byte[] data;             // File content
    private String originalFilename; // Optional custom name
    private Map<String, String> metadata;  // Azure blob metadata
    private UploadPriority priority; // LOW, NORMAL, HIGH, CRITICAL
    private Instant createdAt;       // Request timestamp
}
```

### UploadResponse

```java
@Data
@Builder
public class UploadResponse {
    private String uploadId;         // UUID for tracking
    private String blobUrl;          // Full Azure URL
    private String blobName;         // Path within container
    private String containerName;    // Target container
    private long sizeInBytes;        // File size
    private String contentType;      // MIME type
    private String contentMd5;       // Integrity hash
    private UploadStatus status;     // SUCCESS, FAILED, PENDING
    private Instant uploadedAt;      // Completion time
    private long uploadDurationMs;   // Time taken
    private String errorMessage;     // Error details if failed
}
```

### BatchUploadResponse

```java
@Data
@Builder
public class BatchUploadResponse {
    private String batchId;              // Batch identifier
    private int totalFiles;              // Total in batch
    private int successCount;            // Successful uploads
    private int failedCount;             // Failed uploads
    private List<UploadResponse> results; // Individual results
    private BatchStatus status;          // COMPLETED, PARTIAL_SUCCESS, FAILED
    private Instant startedAt;           // Batch start time
    private Instant completedAt;         // Batch end time
    private long totalDurationMs;        // Total processing time
    private double averageFilesPerSecond; // Throughput metric
}
```

## Configuration Classes

### AsyncConfig

```java
@Configuration
public class AsyncConfig {
    
    @Bean("uploadTaskExecutor")
    public Executor uploadTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);           // Base threads
        executor.setMaxPoolSize(50);            // Max threads under load
        executor.setQueueCapacity(500);         // Pending task buffer
        executor.setThreadNamePrefix("async-upload-");
        executor.setRejectedExecutionHandler(
            new ThreadPoolExecutor.CallerRunsPolicy()  // Backpressure
        );
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        return executor;
    }
}
```

### RetryConfig

```java
@Configuration
public class RetryConfig {
    
    @Bean
    public RetryTemplate retryTemplate() {
        RetryTemplate template = new RetryTemplate();
        
        // Exponential backoff: 1s → 2s → 4s (max 10s)
        ExponentialBackOffPolicy backoff = new ExponentialBackOffPolicy();
        backoff.setInitialInterval(1000L);
        backoff.setMultiplier(2.0);
        backoff.setMaxInterval(10000L);
        template.setBackOffPolicy(backoff);
        
        // Retry these exceptions
        Map<Class<? extends Throwable>, Boolean> retryable = new HashMap<>();
        retryable.put(AzureException.class, true);
        retryable.put(IOException.class, true);
        retryable.put(SocketTimeoutException.class, true);
        
        SimpleRetryPolicy policy = new SimpleRetryPolicy(3, retryable);
        template.setRetryPolicy(policy);
        
        return template;
    }
}
```

## API Specifications

### Upload Endpoints

#### POST /api/v1/{service}/upload

**Request:**
```http
POST /api/v1/orders/upload HTTP/1.1
Host: localhost:8080
Content-Type: application/json
```

**Response (200 OK):**
```json
{
    "uploadId": "550e8400-e29b-41d4-a716-446655440000",
    "blobUrl": "https://storage.blob.core.windows.net/orders/2024/06/15/orders-143052123-a1b2c3d4.json",
    "blobName": "2024/06/15/orders-143052123-a1b2c3d4.json",
    "containerName": "orders",
    "sizeInBytes": 2048,
    "contentType": "application/json",
    "contentMd5": "d41d8cd98f00b204e9800998ecf8427e",
    "status": "SUCCESS",
    "uploadedAt": "2024-06-15T14:30:52.123Z",
    "uploadDurationMs": 156
}
```

**Response (500 Error):**
```json
{
    "uploadId": "550e8400-e29b-41d4-a716-446655440000",
    "status": "FAILED",
    "uploadedAt": "2024-06-15T14:30:52.123Z",
    "errorMessage": "Connection timeout after 3 retry attempts"
}
```

#### POST /api/v1/{service}/upload/batch

**Request:**
```http
POST /api/v1/orders/upload/batch?count=100 HTTP/1.1
Host: localhost:8080
```

**Response (200 OK):**
```json
{
    "batchId": "batch-123e4567-e89b",
    "totalFiles": 100,
    "successCount": 98,
    "failedCount": 2,
    "status": "PARTIAL_SUCCESS",
    "startedAt": "2024-06-15T14:30:00.000Z",
    "completedAt": "2024-06-15T14:30:45.000Z",
    "totalDurationMs": 45000,
    "averageFilesPerSecond": 2.18,
    "results": [
        { "uploadId": "...", "status": "SUCCESS", ... },
        { "uploadId": "...", "status": "FAILED", "errorMessage": "..." }
    ]
}
```

### Health Endpoint

#### GET /actuator/health

**Response:**
```json
{
    "status": "UP",
    "components": {
        "azureStorage": {
            "status": "UP",
            "details": {
                "accountName": "prodstorageaccount",
                "containers": {
                    "orders": true,
                    "payments": true,
                    "notifications": true
                }
            }
        },
        "diskSpace": {
            "status": "UP",
            "details": {
                "total": 107374182400,
                "free": 85899345920,
                "threshold": 10485760
            }
        }
    }
}
```

## Blob Naming Implementation

```java
@Component
public class BlobNameGenerator {
    
    private static final DateTimeFormatter DATE_PATH = 
        DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final DateTimeFormatter TIMESTAMP = 
        DateTimeFormatter.ofPattern("HHmmssSSS");
    
    public String generate(String serviceName, String extension) {
        LocalDate today = LocalDate.now();
        String datePath = today.format(DATE_PATH);
        String timestamp = LocalTime.now().format(TIMESTAMP);
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        
        return String.format("%s/%s-%s-%s.%s", 
            datePath, serviceName, timestamp, uuid, extension);
        // Output: 2024/06/15/orders-143052123-a1b2c3d4.json
    }
}
```

## Error Response Format

```java
@Data
@Builder
public class ErrorResponse {
    private String errorId;      // Unique error tracking ID
    private Instant timestamp;   // When error occurred
    private int status;          // HTTP status code
    private String error;        // HTTP status phrase
    private String message;      // User-friendly message
    private String details;      // Technical details (dev only)
}
```

**Example:**
```json
{
    "errorId": "err-550e8400-e29b-41d4",
    "timestamp": "2024-06-15T14:30:52.123Z",
    "status": 503,
    "error": "Service Unavailable",
    "message": "Azure Blob Storage is temporarily unavailable",
    "details": "Connection timeout to storage.blob.core.windows.net"
}
```

## Metrics Implementation

```java
// Counter metrics
Counter uploadSuccess = Counter.builder("blob.upload.success")
    .description("Successful blob uploads")
    .register(meterRegistry);

Counter uploadFailure = Counter.builder("blob.upload.failure")
    .description("Failed blob uploads")
    .register(meterRegistry);

// Timer metric
Timer uploadTimer = Timer.builder("blob.upload.duration")
    .description("Time taken to upload blobs")
    .register(meterRegistry);

// Usage
uploadTimer.record(() -> {
    // Upload operation
    uploadSuccess.increment();
});
```

## Thread Pool Sizing Rationale

```
For I/O-bound operations (like blob uploads):

Optimal threads = CPU cores × (1 + Wait time / Compute time)

Assumptions:
- 8 CPU cores
- 100ms average wait time (network I/O)
- 10ms compute time (serialization, hashing)

Calculation:
Threads = 8 × (1 + 100/10) = 8 × 11 = 88 threads

Configuration:
- corePoolSize: 10 (handles normal load)
- maxPoolSize: 50 (handles bursts, below calculated max)
- queueCapacity: 500 (buffer for traffic spikes)
```

## Testing Strategy

### Unit Tests
- Service layer logic
- Blob name generation
- Data model serialization
- Utility functions

### Integration Tests
- Controller endpoints
- Azure Storage client (with Azurite)
- Retry mechanism

### Load Tests
- Batch upload performance
- Concurrent uploads
- Retry behavior under failures

