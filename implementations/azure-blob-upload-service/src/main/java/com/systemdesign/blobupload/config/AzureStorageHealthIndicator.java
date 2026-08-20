package com.systemdesign.blobupload.config;

import com.azure.storage.blob.BlobServiceClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Custom Health Indicator for Azure Blob Storage
 * 
 * Reports the health status of the Azure Blob Storage connection.
 * Accessible via /actuator/health endpoint.
 */
@Component("azureStorage")
@Slf4j
public class AzureStorageHealthIndicator implements HealthIndicator {

    private final BlobServiceClient blobServiceClient;
    
    @Value("${azure.storage.containers.orders:orders}")
    private String ordersContainer;
    
    @Value("${azure.storage.containers.payments:payments}")
    private String paymentsContainer;
    
    @Value("${azure.storage.containers.notifications:notifications}")
    private String notificationsContainer;

    public AzureStorageHealthIndicator(BlobServiceClient blobServiceClient) {
        this.blobServiceClient = blobServiceClient;
    }

    @Override
    public Health health() {
        try {
            // Attempt to get account information to verify connectivity
            String accountName = blobServiceClient.getAccountName();
            
            // Check container accessibility
            boolean ordersAccessible = checkContainerAccess(ordersContainer);
            boolean paymentsAccessible = checkContainerAccess(paymentsContainer);
            boolean notificationsAccessible = checkContainerAccess(notificationsContainer);
            
            Health.Builder builder = Health.up()
                    .withDetail("accountName", accountName)
                    .withDetail("containers", new ContainerStatus(
                            ordersAccessible,
                            paymentsAccessible,
                            notificationsAccessible
                    ));
            
            // If any container is not accessible, report as degraded
            if (!ordersAccessible || !paymentsAccessible || !notificationsAccessible) {
                builder = Health.status("DEGRADED")
                        .withDetail("accountName", accountName)
                        .withDetail("containers", new ContainerStatus(
                                ordersAccessible,
                                paymentsAccessible,
                                notificationsAccessible
                        ))
                        .withDetail("message", "One or more containers are not accessible");
            }
            
            return builder.build();
            
        } catch (Exception e) {
            log.error("Azure Storage health check failed", e);
            return Health.down()
                    .withException(e)
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }

    private boolean checkContainerAccess(String containerName) {
        try {
            return blobServiceClient.getBlobContainerClient(containerName).exists() ||
                   blobServiceClient.getBlobContainerClient(containerName).exists();
        } catch (Exception e) {
            log.warn("Container {} accessibility check failed: {}", containerName, e.getMessage());
            return false;
        }
    }

    /**
     * Container status record for health details
     */
    record ContainerStatus(boolean orders, boolean payments, boolean notifications) {}
}

