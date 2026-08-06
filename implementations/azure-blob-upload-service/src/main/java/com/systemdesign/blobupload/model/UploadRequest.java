package com.systemdesign.blobupload.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

/**
 * Request model for file upload operations
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadRequest {
    
    /**
     * Service identifier (e.g., "orders", "payments", "notifications")
     */
    private String serviceName;
    
    /**
     * Content type of the file
     */
    private String contentType;
    
    /**
     * File data as byte array
     */
    private byte[] data;
    
    /**
     * Original filename (optional)
     */
    private String originalFilename;
    
    /**
     * Custom metadata to attach to the blob
     */
    private Map<String, String> metadata;
    
    /**
     * Priority level for upload (affects retry behavior)
     */
    @Builder.Default
    private UploadPriority priority = UploadPriority.NORMAL;
    
    /**
     * Timestamp when the request was created
     */
    @Builder.Default
    private Instant createdAt = Instant.now();
    
    public enum UploadPriority {
        LOW,
        NORMAL,
        HIGH,
        CRITICAL
    }
}

