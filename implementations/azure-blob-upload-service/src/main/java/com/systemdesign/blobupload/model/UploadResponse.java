package com.systemdesign.blobupload.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Response model for file upload operations
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadResponse {
    
    /**
     * Unique identifier for the upload
     */
    private String uploadId;
    
    /**
     * Full blob URL
     */
    private String blobUrl;
    
    /**
     * Blob name (path within container)
     */
    private String blobName;
    
    /**
     * Container name
     */
    private String containerName;
    
    /**
     * Size of uploaded file in bytes
     */
    private long sizeInBytes;
    
    /**
     * Content type of the uploaded file
     */
    private String contentType;
    
    /**
     * MD5 hash of the uploaded content
     */
    private String contentMd5;
    
    /**
     * Upload status
     */
    private UploadStatus status;
    
    /**
     * Timestamp when upload completed
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant uploadedAt;
    
    /**
     * Time taken to upload in milliseconds
     */
    private long uploadDurationMs;
    
    /**
     * Error message if upload failed
     */
    private String errorMessage;
    
    public enum UploadStatus {
        SUCCESS,
        FAILED,
        PENDING,
        RETRYING
    }
    
    /**
     * Factory method for successful upload
     */
    public static UploadResponse success(String uploadId, String blobUrl, String blobName, 
                                         String containerName, long size, String contentType,
                                         String contentMd5, long durationMs) {
        return UploadResponse.builder()
                .uploadId(uploadId)
                .blobUrl(blobUrl)
                .blobName(blobName)
                .containerName(containerName)
                .sizeInBytes(size)
                .contentType(contentType)
                .contentMd5(contentMd5)
                .status(UploadStatus.SUCCESS)
                .uploadedAt(Instant.now())
                .uploadDurationMs(durationMs)
                .build();
    }
    
    /**
     * Factory method for failed upload
     */
    public static UploadResponse failure(String uploadId, String errorMessage) {
        return UploadResponse.builder()
                .uploadId(uploadId)
                .status(UploadStatus.FAILED)
                .uploadedAt(Instant.now())
                .errorMessage(errorMessage)
                .build();
    }
}

