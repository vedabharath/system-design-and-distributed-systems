package com.systemdesign.blobupload.controller;

import com.systemdesign.blobupload.model.BatchUploadResponse;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.service.NotificationUploadService;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;

/**
 * Notification Upload REST Controller
 * 
 * Handles file uploads for the Notification Service.
 * All files are stored in the 'notifications' container as text/log files.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Slf4j
public class NotificationController {

    private final NotificationUploadService notificationUploadService;

    /**
     * Upload a sample notification log file (generates notification data automatically)
     * 
     * POST /api/v1/notifications/upload
     */
    @PostMapping("/upload")
    @Timed(value = "notification.upload", description = "Time taken to upload notification log")
    public ResponseEntity<UploadResponse> uploadSampleNotificationLog() {
        log.info("Received request to upload sample notification log");
        
        UploadResponse response = notificationUploadService.uploadSampleFile();
        
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Upload a custom notification log file
     * 
     * POST /api/v1/notifications/upload/file
     */
    @PostMapping(value = "/upload/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Timed(value = "notification.upload.file", description = "Time taken to upload custom notification log")
    public ResponseEntity<UploadResponse> uploadNotificationFile(
            @RequestParam("file") MultipartFile file) throws IOException {
        
        log.info("Received notification log upload - Name: {}, Size: {} bytes", 
                file.getOriginalFilename(), file.getSize());
        
        UploadResponse response = notificationUploadService.uploadFile(
                file.getBytes(),
                file.getContentType(),
                file.getOriginalFilename()
        );
        
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Upload notification log asynchronously
     * 
     * POST /api/v1/notifications/upload/async
     */
    @PostMapping("/upload/async")
    @Timed(value = "notification.upload.async", description = "Time to initiate async notification log upload")
    public ResponseEntity<CompletableFuture<UploadResponse>> uploadSampleNotificationLogAsync() {
        log.info("Received async request to upload sample notification log");
        
        CompletableFuture<UploadResponse> future = CompletableFuture.supplyAsync(
                () -> notificationUploadService.uploadSampleFile()
        );
        
        return ResponseEntity.accepted().body(future);
    }

    /**
     * Batch upload multiple notification log files
     * 
     * POST /api/v1/notifications/upload/batch?count=100
     */
    @PostMapping("/upload/batch")
    @Timed(value = "notification.upload.batch", description = "Time taken for batch notification log upload")
    public ResponseEntity<BatchUploadResponse> uploadBatchNotificationLogs(
            @RequestParam(value = "count", defaultValue = "10") int count) {
        
        log.info("Received batch upload request for {} notification log files", count);
        
        if (count < 1 || count > 1000) {
            return ResponseEntity.badRequest().build();
        }
        
        BatchUploadResponse response = notificationUploadService.uploadBatchSampleFiles(count);
        
        return ResponseEntity.ok(response);
    }

    /**
     * Generate and upload hourly notification summary
     * 
     * POST /api/v1/notifications/upload/hourly-summary?count=500
     */
    @PostMapping("/upload/hourly-summary")
    @Timed(value = "notification.upload.hourly-summary", description = "Time taken for hourly summary upload")
    public ResponseEntity<UploadResponse> uploadHourlySummary(
            @RequestParam(value = "count", defaultValue = "100") int notificationCount) {
        
        log.info("Generating hourly notification summary with {} entries", notificationCount);
        
        if (notificationCount < 1 || notificationCount > 10000) {
            return ResponseEntity.badRequest().build();
        }
        
        UploadResponse response = notificationUploadService.uploadHourlySummary(notificationCount);
        
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.internalServerError().body(response);
        }
    }
}

