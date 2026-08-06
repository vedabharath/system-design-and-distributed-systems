package com.systemdesign.blobupload.service;

import com.systemdesign.blobupload.model.BatchUploadResponse;
import com.systemdesign.blobupload.model.UploadResponse;

import java.util.concurrent.CompletableFuture;

/**
 * Base interface for file upload services
 */
public interface FileUploadService {
    
    /**
     * Upload a single file
     *
     * @param data        File content as byte array
     * @param contentType MIME type of the file
     * @param fileName    Optional custom filename
     * @return UploadResponse with details
     */
    UploadResponse uploadFile(byte[] data, String contentType, String fileName);
    
    /**
     * Upload a file asynchronously
     *
     * @param data        File content as byte array
     * @param contentType MIME type of the file
     * @param fileName    Optional custom filename
     * @return CompletableFuture with UploadResponse
     */
    CompletableFuture<UploadResponse> uploadFileAsync(byte[] data, String contentType, String fileName);
    
    /**
     * Generate and upload a sample file
     *
     * @return UploadResponse with details
     */
    UploadResponse uploadSampleFile();
    
    /**
     * Batch upload multiple sample files
     *
     * @param count Number of files to generate and upload
     * @return BatchUploadResponse with all results
     */
    BatchUploadResponse uploadBatchSampleFiles(int count);
    
    /**
     * Get the container name for this service
     *
     * @return Container name
     */
    String getContainerName();
    
    /**
     * Get the service name
     *
     * @return Service name
     */
    String getServiceName();
}

