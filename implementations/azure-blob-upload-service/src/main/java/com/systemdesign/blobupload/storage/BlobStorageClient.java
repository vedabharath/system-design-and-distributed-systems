package com.systemdesign.blobupload.storage;

import com.systemdesign.blobupload.model.UploadRequest;
import com.systemdesign.blobupload.model.UploadResponse;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Interface for Azure Blob Storage operations
 * 
 * This interface defines the contract for blob storage operations,
 * allowing for different implementations (production, mock for testing)
 */
public interface BlobStorageClient {

    /**
     * Upload a file to blob storage synchronously
     *
     * @param containerName Target container name
     * @param data          File data as byte array
     * @param contentType   MIME type of the file
     * @param blobName      Name/path of the blob
     * @return UploadResponse with upload details
     */
    UploadResponse upload(String containerName, byte[] data, String contentType, String blobName);

    /**
     * Upload a file to blob storage asynchronously
     *
     * @param containerName Target container name
     * @param data          File data as byte array
     * @param contentType   MIME type of the file
     * @param blobName      Name/path of the blob
     * @return CompletableFuture with UploadResponse
     */
    CompletableFuture<UploadResponse> uploadAsync(String containerName, byte[] data, 
                                                   String contentType, String blobName);

    /**
     * Upload with full request details
     *
     * @param containerName Target container
     * @param request       Upload request with all details
     * @return UploadResponse with upload details
     */
    UploadResponse upload(String containerName, UploadRequest request);

    /**
     * Batch upload multiple files
     *
     * @param containerName Target container
     * @param requests      List of upload requests
     * @return List of UploadResponse for each file
     */
    List<UploadResponse> uploadBatch(String containerName, List<UploadRequest> requests);

    /**
     * Batch upload with parallel processing
     *
     * @param containerName   Target container
     * @param requests        List of upload requests
     * @param parallelism     Number of parallel uploads
     * @return CompletableFuture with list of responses
     */
    CompletableFuture<List<UploadResponse>> uploadBatchAsync(String containerName, 
                                                              List<UploadRequest> requests,
                                                              int parallelism);

    /**
     * Check if a blob exists
     *
     * @param containerName Container name
     * @param blobName      Blob name/path
     * @return true if blob exists
     */
    boolean exists(String containerName, String blobName);

    /**
     * Delete a blob
     *
     * @param containerName Container name
     * @param blobName      Blob name/path
     * @return true if deleted successfully
     */
    boolean delete(String containerName, String blobName);

    /**
     * Ensure container exists, create if not
     *
     * @param containerName Container name
     */
    void ensureContainerExists(String containerName);

    /**
     * Get the URL for a blob
     *
     * @param containerName Container name
     * @param blobName      Blob name/path
     * @return Full URL to the blob
     */
    String getBlobUrl(String containerName, String blobName);
}

