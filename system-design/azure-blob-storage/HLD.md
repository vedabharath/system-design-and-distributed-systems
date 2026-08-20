# Azure Blob Storage File Upload System - High Level Design

## Overview

This document describes the high-level design for a scalable file upload system using Azure Blob Storage, designed to handle multiple services uploading files daily.

## System Requirements

### Functional Requirements
1. Multiple services can upload files to Azure Blob Storage
2. Support different file types (JSON, CSV, LOG/TXT)
3. Organize files by date and service
4. Provide REST APIs for upload operations
5. Support batch uploads
6. Handle upload failures gracefully with retries

### Non-Functional Requirements
1. **Availability**: 99.9% uptime
2. **Latency**: < 500ms for single file upload
3. **Throughput**: 1000+ files per minute
4. **Durability**: 99.999999999% (11 nines) - provided by Azure
5. **Security**: No secrets in code, use Managed Identity

## Architecture Diagram

```
                                    ┌─────────────────────────────────────────────────────────────┐
                                    │                      Azure Cloud                             │
                                    │                                                              │
┌──────────────┐                    │   ┌─────────────────────────────────────────────────────┐  │
│   Client     │                    │   │              Azure App Service / AKS                 │  │
│  (Browser/   │  HTTPS             │   │  ┌─────────────────────────────────────────────┐    │  │
│   API Call)  │───────────────────▶│   │  │         Spring Boot Application              │    │  │
└──────────────┘                    │   │  │                                               │    │  │
                                    │   │  │  ┌───────────┐  ┌───────────┐  ┌───────────┐ │    │  │
                                    │   │  │  │  Order    │  │  Payment  │  │  Notif.   │ │    │  │
                                    │   │  │  │Controller │  │Controller │  │Controller │ │    │  │
                                    │   │  │  └─────┬─────┘  └─────┬─────┘  └─────┬─────┘ │    │  │
                                    │   │  │        │              │              │       │    │  │
                                    │   │  │        ▼              ▼              ▼       │    │  │
                                    │   │  │  ┌───────────┐  ┌───────────┐  ┌───────────┐ │    │  │
                                    │   │  │  │  Order    │  │  Payment  │  │  Notif.   │ │    │  │
                                    │   │  │  │ Service   │  │ Service   │  │ Service   │ │    │  │
                                    │   │  │  └─────┬─────┘  └─────┬─────┘  └─────┬─────┘ │    │  │
                                    │   │  │        │              │              │       │    │  │
                                    │   │  │        └──────────────┼──────────────┘       │    │  │
                                    │   │  │                       │                       │    │  │
                                    │   │  │                       ▼                       │    │  │
                                    │   │  │              ┌─────────────────┐              │    │  │
                                    │   │  │              │  Azure Blob     │              │    │  │
                                    │   │  │              │  Storage Client │              │    │  │
                                    │   │  │              │  (with Retry)   │              │    │  │
                                    │   │  │              └────────┬────────┘              │    │  │
                                    │   │  │                       │                       │    │  │
                                    │   │  └───────────────────────┼───────────────────────┘    │  │
                                    │   │                          │                            │  │
                                    │   └──────────────────────────┼────────────────────────────┘  │
                                    │                              │                               │
                                    │                              │ Managed Identity              │
                                    │                              │                               │
                                    │                              ▼                               │
                                    │   ┌─────────────────────────────────────────────────────┐   │
                                    │   │            Azure Blob Storage Account                │   │
                                    │   │                                                      │   │
                                    │   │   ┌────────────┐  ┌────────────┐  ┌──────────────┐  │   │
                                    │   │   │  orders    │  │  payments  │  │ notifications│  │   │
                                    │   │   │ container  │  │ container  │  │  container   │  │   │
                                    │   │   │            │  │            │  │              │  │   │
                                    │   │   │ 2024/      │  │ 2024/      │  │ 2024/        │  │   │
                                    │   │   │  └─06/     │  │  └─06/     │  │  └─06/       │  │   │
                                    │   │   │    └─15/   │  │    └─15/   │  │    └─15/     │  │   │
                                    │   │   │      *.json│  │      *.csv │  │      *.log   │  │   │
                                    │   │   └────────────┘  └────────────┘  └──────────────┘  │   │
                                    │   │                                                      │   │
                                    │   └─────────────────────────────────────────────────────┘   │
                                    │                                                              │
                                    └──────────────────────────────────────────────────────────────┘
```

## Component Design

### 1. REST API Layer (Controllers)

```
POST /api/v1/orders/upload        → OrderController
POST /api/v1/payments/upload      → PaymentController  
POST /api/v1/notifications/upload → NotificationController
```

**Responsibilities:**
- Accept HTTP requests
- Validate input
- Delegate to service layer
- Return standardized responses

### 2. Service Layer

**AbstractFileUploadService** provides common functionality:
- Date-based blob naming
- Metrics tracking
- Batch processing logic

**Concrete Services:**
- `OrderUploadService` - Generates/uploads JSON
- `PaymentUploadService` - Generates/uploads CSV
- `NotificationUploadService` - Generates/uploads LOG

### 3. Storage Layer

**BlobStorageClient** interface abstracts Azure SDK:
- Synchronous uploads
- Asynchronous uploads
- Batch uploads
- Retry handling

**AzureBlobStorageClient** implements:
- Connection to Azure Blob Storage
- Exponential backoff retry
- Metrics collection
- Error handling

## Data Flow

### Single File Upload

```
1. Client → POST /api/v1/orders/upload
2. OrderController receives request
3. OrderUploadService generates Order JSON
4. BlobNameGenerator creates path: 2024/06/15/orders-143052123-abc12345.json
5. AzureBlobStorageClient uploads to Azure
6. Retry on failure (up to 3 attempts)
7. Return UploadResponse with blob URL
```

### Batch Upload (1000 files)

```
1. Client → POST /api/v1/orders/upload/batch?count=1000
2. OrderController validates count
3. OrderUploadService.uploadBatchSampleFiles(1000)
4. Split into chunks of 100
5. Process chunks in parallel (10 threads)
6. Aggregate results
7. Return BatchUploadResponse with statistics
```

## Blob Naming Strategy

```
Path: yyyy/MM/dd/service-HHmmssSSS-uuid8.ext

Example: 2024/06/15/orders-143052123-a1b2c3d4.json

Components:
├── 2024/06/15/    → Date path (enables lifecycle management)
├── orders-        → Service identifier
├── 143052123-     → Timestamp (HHmmssSSS)
├── a1b2c3d4       → UUID (8 chars for uniqueness)
└── .json          → File extension
```

**Benefits:**
1. Natural time-based organization
2. Easy to query by date range
3. Supports lifecycle policies
4. Unique names prevent collisions

## Error Handling

### Retry Strategy

```
┌─────────────┐
│  Attempt 1  │──── Success ───▶ Return Result
└──────┬──────┘
       │ Fail
       ▼
   Wait 1 sec
       │
┌──────┴──────┐
│  Attempt 2  │──── Success ───▶ Return Result  
└──────┬──────┘
       │ Fail
       ▼
   Wait 2 sec
       │
┌──────┴──────┐
│  Attempt 3  │──── Success ───▶ Return Result
└──────┬──────┘
       │ Fail
       ▼
   Throw Exception
```

### Retryable Exceptions
- AzureException
- IOException
- SocketTimeoutException
- ConnectException

## Security Design

### Development Environment
```yaml
# Use connection string with Azurite (local emulator)
azure:
  storage:
    connection-string: "DefaultEndpointsProtocol=http;..."
```

### Production Environment
```yaml
# Use Managed Identity - no secrets!
azure:
  storage:
    use-managed-identity: true
    account-name: prodstorageaccount
```

### Managed Identity Flow
```
1. Application runs on Azure (App Service/AKS)
2. Azure assigns System Managed Identity
3. Admin grants "Storage Blob Data Contributor" role
4. SDK uses DefaultAzureCredential
5. Azure AD authenticates automatically
6. No secrets to manage or rotate
```

## Capacity Planning

### Azure Storage Limits

| Metric | Limit |
|--------|-------|
| Max account size | 5 PB |
| Max blob size | 190.7 TB |
| Max requests/sec | 20,000 |
| Max ingress | 10 Gbps |
| Max egress | 50 Gbps |

### Throughput Calculation

**Assumptions:**
- Average file size: 10 KB
- Network latency: 50ms
- Parallel uploads: 50 threads

**Calculation:**
```
Files per second = Threads × (1000ms / Latency)
                 = 50 × (1000 / 50)
                 = 1000 files/second
                 = 3.6 million files/hour
```

### When to Scale

| Indicator | Action |
|-----------|--------|
| >15K requests/sec sustained | Add second storage account |
| >80% egress bandwidth | Enable CDN or add account |
| Regional compliance | Separate accounts per region |
| Performance isolation needed | Dedicated account per service |

## Monitoring

### Health Check Endpoint

```
GET /actuator/health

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

| Metric | Type | Description |
|--------|------|-------------|
| blob.upload.success | Counter | Successful uploads |
| blob.upload.failure | Counter | Failed uploads |
| blob.upload.duration | Timer | Upload latency |
| blob.upload.bytes | Counter | Total bytes uploaded |
| blob.upload.retry | Counter | Retry attempts |

### Alerting Rules

```
# High failure rate
blob.upload.failure / blob.upload.success > 0.05

# High latency
blob.upload.duration.p95 > 2000ms

# Retry storms
rate(blob.upload.retry) > 100/min
```

## Cost Optimization

### Storage Tiers

```
Hot Tier (0-30 days)
    │ Frequently accessed
    │ Highest storage cost, lowest access cost
    ▼
Cool Tier (30-90 days)  
    │ Infrequently accessed
    │ Lower storage cost, higher access cost
    ▼
Archive Tier (90+ days)
    │ Rarely accessed
    │ Lowest storage cost, highest access cost
    ▼
Delete (365+ days)
    │ Compliance retention met
    └─ Data removed
```

### Lifecycle Policy

```json
{
  "rules": [
    {
      "name": "tieringRule",
      "definition": {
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

### Monthly Cost Estimate (US East)

| Scenario | Hot | + Lifecycle |
|----------|-----|-------------|
| 100 GB/day × 30 days = 3 TB | ~$60/month | ~$35/month |
| 1 TB/day × 30 days = 30 TB | ~$600/month | ~$350/month |

## Deployment Architecture

### Single Region

```
┌─────────────────────────────────────────┐
│           Azure Region (East US)         │
│                                          │
│  ┌──────────────┐   ┌──────────────────┐│
│  │ App Service  │──▶│ Storage Account  ││
│  │ (3 instances)│   │ (LRS redundancy) ││
│  └──────────────┘   └──────────────────┘│
└─────────────────────────────────────────┘
```

### Multi-Region (High Availability)

```
┌─────────────────────────────────────────┐
│        Azure Region (East US)            │
│  ┌──────────────┐   ┌──────────────────┐│
│  │ App Service  │──▶│ Storage Account  ││
│  │ (Primary)    │   │ (RA-GRS)         ││
│  └──────────────┘   └────────┬─────────┘│
└──────────────────────────────┼──────────┘
                               │ Replication
                               ▼
┌─────────────────────────────────────────┐
│        Azure Region (West US)            │
│  ┌──────────────┐   ┌──────────────────┐│
│  │ App Service  │──▶│ Storage Account  ││
│  │ (Failover)   │   │ (Read Replica)   ││
│  └──────────────┘   └──────────────────┘│
└─────────────────────────────────────────┘
```

## Summary

This design provides:
- ✅ Clean architecture with clear separation of concerns
- ✅ Scalable file upload handling for multiple services
- ✅ Robust error handling with retry mechanisms
- ✅ Secure authentication using Managed Identity
- ✅ Cost optimization through lifecycle management
- ✅ Comprehensive monitoring and health checks
- ✅ Easy deployment with Docker support

