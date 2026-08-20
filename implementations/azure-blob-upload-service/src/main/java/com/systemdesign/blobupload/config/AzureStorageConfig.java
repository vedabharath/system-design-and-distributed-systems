package com.systemdesign.blobupload.config;

import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Azure Storage Configuration
 * 
 * Provides BlobServiceClient beans configured for different environments:
 * - Dev: Uses connection string (Azurite or Azure Storage Emulator)
 * - Prod: Uses Managed Identity for secure, secret-less authentication
 */
@Configuration
@Slf4j
public class AzureStorageConfig {

    @Value("${azure.storage.account-name}")
    private String accountName;

    @Value("${azure.storage.endpoint:}")
    private String endpoint;

    @Value("${azure.storage.connection-string:}")
    private String connectionString;

    private final MeterRegistry meterRegistry;

    public AzureStorageConfig(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /**
     * Development profile: Use connection string for local development
     * This supports Azurite (Azure Storage Emulator) for local testing
     */
    @Bean
    @Profile("dev")
    public BlobServiceClient blobServiceClientDev() {
        log.info("Initializing Azure Blob Service Client for DEV environment using connection string");
        
        if (connectionString == null || connectionString.isEmpty()) {
            throw new IllegalStateException("Azure Storage connection string is required for dev profile");
        }

        BlobServiceClient client = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();

        log.info("Azure Blob Service Client initialized successfully for account: {}", 
                client.getAccountName());
        
        // Register metric for client initialization
        meterRegistry.counter("azure.blob.client.init", "profile", "dev").increment();
        
        return client;
    }

    /**
     * Production profile: Use Managed Identity for secure authentication
     * 
     * Managed Identity Benefits:
     * - No secrets to manage or rotate
     * - Automatic credential management by Azure
     * - Works seamlessly with Azure services
     * - Audit trail via Azure AD
     */
    @Bean
    @Profile("prod")
    public BlobServiceClient blobServiceClientProd() {
        log.info("Initializing Azure Blob Service Client for PROD environment using Managed Identity");
        
        String blobEndpoint = endpoint.isEmpty() 
                ? String.format("https://%s.blob.core.windows.net", accountName)
                : endpoint;

        BlobServiceClient client = new BlobServiceClientBuilder()
                .endpoint(blobEndpoint)
                .credential(new DefaultAzureCredentialBuilder().build())
                .buildClient();

        log.info("Azure Blob Service Client initialized with Managed Identity for endpoint: {}", 
                blobEndpoint);
        
        // Register metric for client initialization
        meterRegistry.counter("azure.blob.client.init", "profile", "prod").increment();
        
        return client;
    }

    /**
     * Default profile (no profile specified): Use connection string if available,
     * otherwise fall back to Managed Identity
     */
    @Bean
    @Profile("default")
    public BlobServiceClient blobServiceClientDefault() {
        log.info("Initializing Azure Blob Service Client for DEFAULT environment");
        
        if (connectionString != null && !connectionString.isEmpty()) {
            log.info("Using connection string authentication");
            return new BlobServiceClientBuilder()
                    .connectionString(connectionString)
                    .buildClient();
        } else {
            log.info("Using Managed Identity authentication");
            String blobEndpoint = String.format("https://%s.blob.core.windows.net", accountName);
            return new BlobServiceClientBuilder()
                    .endpoint(blobEndpoint)
                    .credential(new DefaultAzureCredentialBuilder().build())
                    .buildClient();
        }
    }
}

