package com.systemdesign.blobupload.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.systemdesign.blobupload.model.Order;
import com.systemdesign.blobupload.model.UploadRequest;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.storage.BlobStorageClient;
import com.systemdesign.blobupload.util.BlobNameGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Order Service - Uploads JSON files to the 'orders' container
 * 
 * This service handles order data uploads in JSON format.
 * Use case: Daily order exports, order confirmations, order history backups
 */
@Service
@Slf4j
public class OrderUploadService extends AbstractFileUploadService {

    private static final String SERVICE_NAME = "orders";
    private static final String CONTENT_TYPE = "application/json";
    private static final String FILE_EXTENSION = "json";
    
    private final ObjectMapper objectMapper;
    
    @Value("${azure.storage.containers.orders:orders}")
    private String containerName;

    public OrderUploadService(BlobStorageClient blobStorageClient,
                              BlobNameGenerator blobNameGenerator,
                              MeterRegistry meterRegistry) {
        super(blobStorageClient, blobNameGenerator, meterRegistry);
        
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Override
    public UploadResponse uploadSampleFile() {
        log.info("Generating sample order JSON file");
        
        Order order = Order.generateSample();
        
        try {
            byte[] jsonData = objectMapper.writeValueAsBytes(order);
            
            Map<String, String> metadata = new HashMap<>();
            metadata.put("orderId", order.getOrderId());
            metadata.put("customerId", order.getCustomerId());
            metadata.put("orderStatus", order.getStatus().name());
            metadata.put("totalAmount", order.getTotalAmount().toString());
            
            log.debug("Generated order: {} with {} items, total: {}", 
                    order.getOrderId(), order.getItems().size(), order.getTotalAmount());
            
            return uploadFile(jsonData, CONTENT_TYPE, null);
            
        } catch (Exception e) {
            log.error("Failed to generate order JSON", e);
            return UploadResponse.failure(java.util.UUID.randomUUID().toString(), 
                    "Failed to generate order JSON: " + e.getMessage());
        }
    }

    @Override
    protected UploadRequest createSampleUploadRequest() {
        Order order = Order.generateSample();
        
        try {
            byte[] jsonData = objectMapper.writeValueAsBytes(order);
            
            Map<String, String> metadata = new HashMap<>();
            metadata.put("orderId", order.getOrderId());
            metadata.put("customerId", order.getCustomerId());
            metadata.put("orderStatus", order.getStatus().name());
            
            String blobName = blobNameGenerator.generate(SERVICE_NAME, FILE_EXTENSION);
            
            return UploadRequest.builder()
                    .serviceName(SERVICE_NAME)
                    .contentType(CONTENT_TYPE)
                    .data(jsonData)
                    .originalFilename(blobName)
                    .metadata(metadata)
                    .build();
                    
        } catch (Exception e) {
            log.error("Failed to create order upload request", e);
            throw new RuntimeException("Failed to create order upload request", e);
        }
    }

    @Override
    protected String getFileExtension() {
        return FILE_EXTENSION;
    }

    @Override
    public String getContainerName() {
        return containerName;
    }

    @Override
    public String getServiceName() {
        return SERVICE_NAME;
    }
    
    /**
     * Upload a specific order
     *
     * @param order The order to upload
     * @return UploadResponse
     */
    public UploadResponse uploadOrder(Order order) {
        try {
            byte[] jsonData = objectMapper.writeValueAsBytes(order);
            return uploadFile(jsonData, CONTENT_TYPE, null);
        } catch (Exception e) {
            log.error("Failed to upload order: {}", order.getOrderId(), e);
            return UploadResponse.failure(java.util.UUID.randomUUID().toString(), e.getMessage());
        }
    }
}

