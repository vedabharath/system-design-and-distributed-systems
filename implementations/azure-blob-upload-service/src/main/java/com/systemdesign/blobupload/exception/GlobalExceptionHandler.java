package com.systemdesign.blobupload.exception;

import com.azure.core.exception.AzureException;
import com.azure.storage.blob.models.BlobStorageException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.UUID;

/**
 * Global Exception Handler
 * 
 * Provides consistent error responses across all controllers.
 * Handles Azure-specific exceptions and general application errors.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Handle Azure Blob Storage specific exceptions
     */
    @ExceptionHandler(BlobStorageException.class)
    public ResponseEntity<ErrorResponse> handleBlobStorageException(BlobStorageException ex) {
        String errorId = UUID.randomUUID().toString();
        
        log.error("Blob Storage error [{}]: Status={}, ErrorCode={}, Message={}", 
                errorId, ex.getStatusCode(), ex.getErrorCode(), ex.getMessage());
        
        HttpStatus status = mapBlobStorageErrorToHttpStatus(ex.getStatusCode());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorId(errorId)
                .timestamp(Instant.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message("Azure Blob Storage error: " + ex.getErrorCode())
                .details(ex.getMessage())
                .build();
        
        return ResponseEntity.status(status).body(response);
    }

    /**
     * Handle custom blob storage exceptions
     */
    @ExceptionHandler(com.systemdesign.blobupload.exception.BlobStorageException.class)
    public ResponseEntity<ErrorResponse> handleCustomBlobStorageException(
            com.systemdesign.blobupload.exception.BlobStorageException ex) {
        
        String errorId = UUID.randomUUID().toString();
        
        log.error("Custom Blob Storage error [{}]: Container={}, Blob={}, ErrorCode={}", 
                errorId, ex.getContainerName(), ex.getBlobName(), ex.getErrorCode(), ex);
        
        HttpStatus status = mapErrorCodeToHttpStatus(ex.getErrorCode());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorId(errorId)
                .timestamp(Instant.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(ex.getMessage())
                .details(String.format("Container: %s, Blob: %s", ex.getContainerName(), ex.getBlobName()))
                .build();
        
        return ResponseEntity.status(status).body(response);
    }

    /**
     * Handle Azure SDK general exceptions
     */
    @ExceptionHandler(AzureException.class)
    public ResponseEntity<ErrorResponse> handleAzureException(AzureException ex) {
        String errorId = UUID.randomUUID().toString();
        
        log.error("Azure SDK error [{}]: {}", errorId, ex.getMessage(), ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorId(errorId)
                .timestamp(Instant.now())
                .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                .error("Azure Service Error")
                .message("An error occurred while communicating with Azure services")
                .details(ex.getMessage())
                .build();
        
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    /**
     * Handle file size exceeded
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxSizeException(MaxUploadSizeExceededException ex) {
        String errorId = UUID.randomUUID().toString();
        
        log.warn("File size exceeded [{}]: {}", errorId, ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorId(errorId)
                .timestamp(Instant.now())
                .status(HttpStatus.PAYLOAD_TOO_LARGE.value())
                .error("File Too Large")
                .message("The uploaded file exceeds the maximum allowed size")
                .details(ex.getMessage())
                .build();
        
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(response);
    }

    /**
     * Handle illegal arguments
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        String errorId = UUID.randomUUID().toString();
        
        log.warn("Invalid argument [{}]: {}", errorId, ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorId(errorId)
                .timestamp(Instant.now())
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Invalid Request")
                .message(ex.getMessage())
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * Handle all other exceptions
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        String errorId = UUID.randomUUID().toString();
        
        log.error("Unexpected error [{}]: {}", errorId, ex.getMessage(), ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorId(errorId)
                .timestamp(Instant.now())
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Internal Server Error")
                .message("An unexpected error occurred. Please try again later.")
                .details("Error ID: " + errorId)
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    /**
     * Map Azure Blob Storage error codes to HTTP status
     */
    private HttpStatus mapBlobStorageErrorToHttpStatus(int statusCode) {
        return switch (statusCode) {
            case 400 -> HttpStatus.BAD_REQUEST;
            case 401, 403 -> HttpStatus.FORBIDDEN;
            case 404 -> HttpStatus.NOT_FOUND;
            case 409 -> HttpStatus.CONFLICT;
            case 412 -> HttpStatus.PRECONDITION_FAILED;
            case 429 -> HttpStatus.TOO_MANY_REQUESTS;
            case 500, 503 -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Map custom error codes to HTTP status
     */
    private HttpStatus mapErrorCodeToHttpStatus(
            com.systemdesign.blobupload.exception.BlobStorageException.ErrorCode errorCode) {
        return switch (errorCode) {
            case CONTAINER_NOT_FOUND, BLOB_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case AUTHENTICATION_FAILED -> HttpStatus.UNAUTHORIZED;
            case AUTHORIZATION_FAILED -> HttpStatus.FORBIDDEN;
            case QUOTA_EXCEEDED -> HttpStatus.TOO_MANY_REQUESTS;
            case TIMEOUT, NETWORK_ERROR -> HttpStatus.GATEWAY_TIMEOUT;
            case INVALID_CONTENT -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Error response model
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ErrorResponse {
        private String errorId;
        private Instant timestamp;
        private int status;
        private String error;
        private String message;
        private String details;
    }
}

