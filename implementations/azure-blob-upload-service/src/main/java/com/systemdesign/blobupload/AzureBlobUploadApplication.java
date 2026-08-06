package com.systemdesign.blobupload;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Azure Blob Upload Service Application
 * 
 * This application demonstrates a production-ready approach to uploading files
 * to Azure Blob Storage from multiple services (Orders, Payments, Notifications).
 * 
 * Key Features:
 * - Clean Architecture (Controller → Service → Storage Client)
 * - Async parallel uploads using CompletableFuture
 * - Retry mechanism with exponential backoff
 * - Support for Managed Identity (production) and Connection String (dev)
 * - Date-based blob organization
 * - Comprehensive metrics and health checks
 * 
 * @author System Design Team
 * @version 1.0.0
 */
@SpringBootApplication
@EnableAsync
@EnableRetry
public class AzureBlobUploadApplication {

    public static void main(String[] args) {
        SpringApplication.run(AzureBlobUploadApplication.class, args);
    }
}

