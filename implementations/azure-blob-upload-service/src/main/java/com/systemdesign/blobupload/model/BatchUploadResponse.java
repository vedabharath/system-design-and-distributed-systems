package com.systemdesign.blobupload.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Response model for batch upload operations
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchUploadResponse {
    
    /**
     * Unique batch identifier
     */
    private String batchId;
    
    /**
     * Total number of files in batch
     */
    private int totalFiles;
    
    /**
     * Number of successful uploads
     */
    private int successCount;
    
    /**
     * Number of failed uploads
     */
    private int failedCount;
    
    /**
     * Individual upload results
     */
    private List<UploadResponse> results;
    
    /**
     * Overall batch status
     */
    private BatchStatus status;
    
    /**
     * Batch start time
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant startedAt;
    
    /**
     * Batch completion time
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant completedAt;
    
    /**
     * Total duration in milliseconds
     */
    private long totalDurationMs;
    
    /**
     * Average upload speed (files per second)
     */
    private double averageFilesPerSecond;
    
    public enum BatchStatus {
        COMPLETED,
        PARTIAL_SUCCESS,
        FAILED,
        IN_PROGRESS
    }
    
    /**
     * Calculate and set derived statistics
     */
    public void calculateStats() {
        if (results != null) {
            this.successCount = (int) results.stream()
                    .filter(r -> r.getStatus() == UploadResponse.UploadStatus.SUCCESS)
                    .count();
            this.failedCount = totalFiles - successCount;
            
            if (totalDurationMs > 0) {
                this.averageFilesPerSecond = (successCount * 1000.0) / totalDurationMs;
            }
            
            if (failedCount == 0) {
                this.status = BatchStatus.COMPLETED;
            } else if (successCount > 0) {
                this.status = BatchStatus.PARTIAL_SUCCESS;
            } else {
                this.status = BatchStatus.FAILED;
            }
        }
    }
}

