# Azure Blob Upload Service

A production-ready Spring Boot application demonstrating scalable file upload design using Azure Blob Storage. This service simulates multiple services (Orders, Payments, Notifications) uploading files daily to Azure Blob Storage.

## 📋 Table of Contents

- [Architecture Overview](#architecture-overview)
- [Features](#features)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [API Reference](#api-reference)
- [Configuration](#configuration)
- [Azure Storage Design](#azure-storage-design)
- [Security](#security)
- [Monitoring](#monitoring)
- [Performance & Scaling](#performance--scaling)
- [Cost Optimization](#cost-optimization)
- [Load Testing](#load-testing)

## 🏗 Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           Azure Blob Upload Service                          │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌──────────────┐    ┌──────────────┐    ┌─────────────────────────────┐   │
│  │   REST API   │───▶│   Services   │───▶│   Azure Blob Storage Client │   │
│  │  Controllers │    │              │    │                              │   │
│  └──────────────┘    └──────────────┘    └──────────────┬──────────────┘   │
│        │                    │                           │                   │
│        │                    │                           ▼                   │
│        │                    │              ┌─────────────────────────────┐  │
│        │                    │              │     Azure Blob Storage      │  │
│        │                    │              │  ┌───────┬───────┬───────┐ │  │
│        │                    │              │  │orders │payment│notif. │ │  │
│        │                    │              │  └───────┴───────┴───────┘ │  │
│        │                    │              └─────────────────────────────┘  │
│        ▼                    ▼                                               │
│  ┌──────────────┐    ┌──────────────┐                                      │
│  │   Metrics    │    │    Retry     │                                      │
│  │  (Micrometer)│    │  (Exp.Back.) │                                      │
│  └──────────────┘    └──────────────┘                                      │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Clean Architecture Layers

```
Controller (REST API)
    │
    ▼
Service (Business Logic)
    │
    ▼
Storage Client (Azure SDK)
    │
    ▼
Azure Blob Storage
```

## ✨ Features

### Core Features
- **Multi-Service Upload Simulation**: Orders (JSON), Payments (CSV), Notifications (LOG)
- **Async Parallel Uploads**: Using CompletableFuture and @Async
- **Retry with Exponential Backoff**: Spring Retry integration
- **Date-Based Organization**: `yyyy/MM/dd/service-timestamp-uuid.ext`
- **Batch Upload Support**: Upload up to 1000 files in parallel

### Advanced Features
- **Azure Queue Integration**: Async upload processing (optional)
- **Health Checks**: Custom Azure Storage health indicator
- **Metrics**: Micrometer with Prometheus support
- **Global Exception Handling**: Consistent error responses
- **Profile-Based Configuration**: dev, prod environments

## 🛠 Tech Stack

| Technology | Version | Purpose |
|------------|---------|---------|
| Java | 17+ | Runtime |
| Spring Boot | 3.2.4 | Framework |
| Gradle | 8.x | Build tool |
| Azure Storage Blob SDK | 12.25.x | Azure integration |
| Azure Identity | 1.11.x | Authentication |
| Spring Retry | 2.0.5 | Retry mechanism |
| Micrometer | Latest | Metrics |
| Logback | Latest | Logging |
| JUnit 5 | Latest | Testing |

## 📁 Project Structure

```
azure-blob-upload-service/
├── src/
│   ├── main/
│   │   ├── java/com/systemdesign/blobupload/
│   │   │   ├── AzureBlobUploadApplication.java
│   │   │   ├── config/
│   │   │   │   ├── AsyncConfig.java
│   │   │   │   ├── AzureStorageConfig.java
│   │   │   │   ├── AzureStorageHealthIndicator.java
│   │   │   │   └── RetryConfig.java
│   │   │   ├── controller/
│   │   │   │   ├── OrderController.java
│   │   │   │   ├── PaymentController.java
│   │   │   │   └── NotificationController.java
│   │   │   ├── exception/
│   │   │   │   ├── BlobStorageException.java
│   │   │   │   └── GlobalExceptionHandler.java
│   │   │   ├── loadtest/
│   │   │   │   └── LoadTestRunner.java
│   │   │   ├── model/
│   │   │   │   ├── Order.java
│   │   │   │   ├── Payment.java
│   │   │   │   ├── Notification.java
│   │   │   │   ├── UploadRequest.java
│   │   │   │   ├── UploadResponse.java
│   │   │   │   └── BatchUploadResponse.java
│   │   │   ├── queue/
│   │   │   │   ├── AzureQueueService.java
│   │   │   │   └── QueueWorker.java
│   │   │   ├── service/
│   │   │   │   ├── FileUploadService.java
│   │   │   │   ├── AbstractFileUploadService.java
│   │   │   │   ├── OrderUploadService.java
│   │   │   │   ├── PaymentUploadService.java
│   │   │   │   └── NotificationUploadService.java
│   │   │   ├── storage/
│   │   │   │   ├── BlobStorageClient.java
│   │   │   │   └── AzureBlobStorageClient.java
│   │   │   └── util/
│   │   │       ├── BlobNameGenerator.java
│   │   │       └── FileUtils.java
│   │   └── resources/
│   │       ├── application.yml
│   │       └── logback-spring.xml
│   └── test/
│       ├── java/...
│       └── resources/
│           └── application-test.yml
├── docker/
│   └── prometheus.yml
├── build.gradle
├── settings.gradle
├── Dockerfile
├── docker-compose.yml
└── README.md
```

## 🚀 Getting Started

### Prerequisites

- Java 17 or higher
- Gradle 8.x
- Docker (for local Azure Storage emulator)
- Azure Storage Account (for production)

### Local Development Setup

1. **Clone and navigate to the project**
   ```bash
   cd implementations/azure-blob-upload-service
   ```

2. **Start Azurite (Local Azure Storage Emulator)**
   ```bash
   docker-compose up azurite -d
   ```

3. **Run the application**
   ```bash
   ./gradlew bootRun
   ```

4. **Or use Docker Compose for everything**
   ```bash
   docker-compose up --build
   ```

### Quick Test

```bash
# Upload a sample order (JSON)
curl -X POST http://localhost:8080/api/v1/orders/upload

# Upload a sample payment (CSV)
curl -X POST http://localhost:8080/api/v1/payments/upload

# Upload a sample notification log (LOG)
curl -X POST http://localhost:8080/api/v1/notifications/upload

# Batch upload 100 orders
curl -X POST "http://localhost:8080/api/v1/orders/upload/batch?count=100"
```

## 📡 API Reference

### Order Service

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/orders/upload` | Upload sample order JSON |
| POST | `/api/v1/orders/upload/file` | Upload custom file |
| POST | `/api/v1/orders/upload/async` | Async upload |
| POST | `/api/v1/orders/upload/batch?count=N` | Batch upload N files |

### Payment Service

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/payments/upload` | Upload sample payment CSV |
| POST | `/api/v1/payments/upload/file` | Upload custom file |
| POST | `/api/v1/payments/upload/daily-report?transactions=N` | Generate daily report |
| POST | `/api/v1/payments/upload/batch?count=N` | Batch upload N files |

### Notification Service

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/notifications/upload` | Upload sample notification log |
| POST | `/api/v1/notifications/upload/file` | Upload custom file |
| POST | `/api/v1/notifications/upload/hourly-summary?count=N` | Generate hourly summary |
| POST | `/api/v1/notifications/upload/batch?count=N` | Batch upload N files |

### Health & Metrics

| Endpoint | Description |
|----------|-------------|
| `/actuator/health` | Health check with Azure Storage status |
| `/actuator/metrics` | Application metrics |
| `/actuator/prometheus` | Prometheus metrics endpoint |

## ⚙️ Configuration

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `SPRING_PROFILES_ACTIVE` | Active profile (dev/prod) | dev |
| `AZURE_STORAGE_ACCOUNT_NAME` | Storage account name | - |
| `AZURE_STORAGE_CONNECTION_STRING` | Connection string (dev only) | - |
| `AZURE_STORAGE_ENDPOINT` | Custom endpoint URL | - |

### application.yml Key Settings

```yaml
azure:
  storage:
    account-name: ${AZURE_STORAGE_ACCOUNT_NAME}
    connection-string: ${AZURE_STORAGE_CONNECTION_STRING}
    containers:
      orders: orders
      payments: payments
      notifications: notifications

upload:
  async:
    core-pool-size: 10
    max-pool-size: 50
  retry:
    max-attempts: 3
    initial-interval: 1000
    multiplier: 2.0
```

## 🗄 Azure Storage Design

### Why Single Storage Account?

We use a **single Azure Storage Account (GPv2)** with multiple containers for the following reasons:

1. **Cost Efficiency**: One account = one set of management overhead
2. **Simplified Access Control**: Single set of access keys/managed identity
3. **Sufficient Throughput**: Standard GPv2 provides up to 20,000 requests/sec
4. **Unified Billing**: Easier cost tracking and allocation
5. **Shared Lifecycle Policies**: Apply uniform data retention rules

### When to Use Multiple Storage Accounts

Consider multiple accounts when:

| Scenario | Reason |
|----------|--------|
| **Exceeding limits** | >500 TB storage or >20K requests/sec |
| **Geo-redundancy needs differ** | Critical data needs GRS, logs need LRS |
| **Compliance isolation** | Regulatory requirements for data separation |
| **Performance isolation** | Prevent noisy neighbor effects |
| **Different access patterns** | Hot vs. archive access needs |

### Container Structure

```
Storage Account: prodstorageaccount
├── orders/
│   └── 2024/06/15/
│       ├── orders-120000123-abc12345.json
│       └── orders-120500456-def67890.json
├── payments/
│   └── 2024/06/15/
│       └── payments-130000789-ghi11111.csv
└── notifications/
    └── 2024/06/15/
        └── notifications-140000012-jkl22222.log
```

### Blob Naming Convention

```
yyyy/MM/dd/service-timestamp-uuid.ext

Example: 2024/06/15/orders-143052123-a1b2c3d4.json

Components:
- Date path: Enables lifecycle management by date
- Service: Identifies source system
- Timestamp: HHmmssSSS for ordering
- UUID: 8 chars for uniqueness
- Extension: File type identifier
```

### Lifecycle Management

Configure tiered storage for cost optimization:

```
Hot Tier (0-30 days)
    ↓ After 30 days
Cool Tier (30-90 days)
    ↓ After 90 days  
Archive Tier (90+ days)
    ↓ After 365 days
Delete
```

**Azure Portal Configuration:**

1. Go to Storage Account → Data management → Lifecycle management
2. Add rule with conditions:
   - Move to Cool tier: 30 days after creation
   - Move to Archive tier: 90 days after creation
   - Delete: 365 days after creation

**ARM Template Example:**

```json
{
  "rules": [
    {
      "name": "orderLifecycle",
      "type": "Lifecycle",
      "definition": {
        "filters": {
          "blobTypes": ["blockBlob"],
          "prefixMatch": ["orders/"]
        },
        "actions": {
          "baseBlob": {
            "tierToCool": {"daysAfterCreationGreaterThan": 30},
            "tierToArchive": {"daysAfterCreationGreaterThan": 90},
            "delete": {"daysAfterCreationGreaterThan": 365}
          }
        }
      }
    }
  ]
}
```

## 🔒 Security

### Development (Connection String)

```yaml
# For local development with Azurite
azure:
  storage:
    connection-string: "DefaultEndpointsProtocol=http;AccountName=devstoreaccount1;..."
```

### Production (Managed Identity)

**Recommended approach - No secrets in code or config!**

```yaml
# Production configuration
azure:
  storage:
    use-managed-identity: true
    account-name: prodstorageaccount
```

**Setup Steps:**

1. **Enable Managed Identity on your Azure resource** (App Service, AKS, VM)
   ```bash
   az webapp identity assign --name MyApp --resource-group MyRG
   ```

2. **Assign Storage Blob Data Contributor role**
   ```bash
   az role assignment create \
     --assignee <managed-identity-principal-id> \
     --role "Storage Blob Data Contributor" \
     --scope /subscriptions/<sub>/resourceGroups/<rg>/providers/Microsoft.Storage/storageAccounts/<account>
   ```

3. **Application uses DefaultAzureCredential** (automatic)
   ```java
   new BlobServiceClientBuilder()
       .endpoint(endpoint)
       .credential(new DefaultAzureCredentialBuilder().build())
       .buildClient();
   ```

## 📊 Monitoring

### Health Check Response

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
    }
  }
}
```

### Key Metrics

| Metric | Description |
|--------|-------------|
| `blob.upload.success` | Successful upload count |
| `blob.upload.failure` | Failed upload count |
| `blob.upload.duration` | Upload time histogram |
| `blob.upload.bytes` | Bytes uploaded |
| `blob.upload.retry` | Retry count |
| `service.upload.total` | Per-service upload total |

### Prometheus Query Examples

```promql
# Upload success rate
rate(blob_upload_success_total[5m]) / rate(blob_upload_total[5m]) * 100

# Average upload duration
histogram_quantile(0.95, rate(blob_upload_duration_seconds_bucket[5m]))

# Uploads per second by service
rate(service_upload_total[1m])
```

## ⚡ Performance & Scaling

### Azure Storage Limits

| Metric | Limit |
|--------|-------|
| Max storage account size | 5 PB |
| Max blob size | 190.7 TB (block blob) |
| Max requests per second | 20,000 (per account) |
| Max ingress | 10 Gbps |
| Max egress | 50 Gbps |

### Scaling Strategies

1. **Horizontal Scaling**: Multiple application instances uploading in parallel
2. **Connection Pooling**: Reuse HTTP connections (handled by SDK)
3. **Parallel Uploads**: Use async with controlled parallelism
4. **Batch Operations**: Group small files into batches
5. **Multiple Accounts**: For >20K requests/sec needs

### Thread Pool Sizing

```yaml
upload:
  async:
    core-pool-size: 10      # Base threads for normal load
    max-pool-size: 50       # Max threads for burst traffic
    queue-capacity: 500     # Pending tasks buffer
```

**Formula for I/O-bound operations:**
```
Optimal threads = CPU cores × (1 + wait_time/compute_time)

For blob uploads (high I/O wait):
Threads = 8 cores × (1 + 100ms/10ms) = 88 threads
```

## 💰 Cost Optimization

### Storage Tiers Comparison

| Tier | Access Cost | Storage Cost | Best For |
|------|-------------|--------------|----------|
| Hot | Low | Highest | Frequently accessed |
| Cool | Medium | Medium | Infrequent access (30+ days) |
| Archive | Highest | Lowest | Rarely accessed (90+ days) |

### Cost Saving Tips

1. **Use Lifecycle Policies**: Auto-tier old data
2. **Choose Appropriate Redundancy**:
   - LRS (Locally redundant): Cheapest, 99.999999999% durability
   - GRS (Geo-redundant): For critical data
3. **Enable Soft Delete Wisely**: Balance recovery needs vs. cost
4. **Use Reserved Capacity**: 1-year commitments for 20%+ savings
5. **Monitor with Cost Analysis**: Set up alerts for anomalies

### Estimated Monthly Cost (US East)

| Data Volume | Hot | Cool (after 30d) | Archive (after 90d) |
|-------------|-----|------------------|---------------------|
| 1 TB | ~$20 | ~$10 | ~$2 |
| 10 TB | ~$200 | ~$100 | ~$20 |
| 100 TB | ~$2,000 | ~$1,000 | ~$200 |

## 🧪 Load Testing

### Run Built-in Load Test

```bash
# Enable load test mode
./gradlew bootRun --args='--loadtest.enabled=true'

# Or via Gradle task
./gradlew loadTest
```

### Sample Load Test Results

```
===========================================
LOAD TEST SUMMARY
===========================================
Total Files: 999
Successful: 995 (99.6%)
Failed: 4 (0.4%)
Total Duration: 45 seconds
Overall Throughput: 22.11 files/second

Per Service Breakdown:
  Orders:        332 success, 1 failed, 7.38 files/sec
  Payments:      331 success, 2 failed, 7.35 files/sec
  Notifications: 332 success, 1 failed, 7.38 files/sec
===========================================
```

## 🐳 Docker Commands

```bash
# Build and run everything
docker-compose up --build

# Run with monitoring stack
docker-compose --profile monitoring up

# View logs
docker-compose logs -f app

# Stop all
docker-compose down

# Clean volumes
docker-compose down -v
```

## 📝 License

This project is part of the system-design-and-distributed-systems learning repository.

## 🤝 Contributing

Feel free to submit issues and enhancement requests!

