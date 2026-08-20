package com.systemdesign.blobupload.exception;

/**
 * Custom exception for Blob Storage operations
 */
public class BlobStorageException extends RuntimeException {

    private final String containerName;
    private final String blobName;
    private final ErrorCode errorCode;

    public BlobStorageException(String message) {
        super(message);
        this.containerName = null;
        this.blobName = null;
        this.errorCode = ErrorCode.UNKNOWN;
    }

    public BlobStorageException(String message, Throwable cause) {
        super(message, cause);
        this.containerName = null;
        this.blobName = null;
        this.errorCode = ErrorCode.UNKNOWN;
    }

    public BlobStorageException(String message, String containerName, String blobName, ErrorCode errorCode) {
        super(message);
        this.containerName = containerName;
        this.blobName = blobName;
        this.errorCode = errorCode;
    }

    public BlobStorageException(String message, String containerName, String blobName, 
                                ErrorCode errorCode, Throwable cause) {
        super(message, cause);
        this.containerName = containerName;
        this.blobName = blobName;
        this.errorCode = errorCode;
    }

    public String getContainerName() {
        return containerName;
    }

    public String getBlobName() {
        return blobName;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public enum ErrorCode {
        CONTAINER_NOT_FOUND,
        BLOB_NOT_FOUND,
        UPLOAD_FAILED,
        DOWNLOAD_FAILED,
        AUTHENTICATION_FAILED,
        AUTHORIZATION_FAILED,
        QUOTA_EXCEEDED,
        TIMEOUT,
        NETWORK_ERROR,
        INVALID_CONTENT,
        UNKNOWN
    }
}

