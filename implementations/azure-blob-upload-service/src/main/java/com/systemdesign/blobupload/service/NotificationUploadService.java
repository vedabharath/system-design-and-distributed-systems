package com.systemdesign.blobupload.service;

import com.systemdesign.blobupload.model.Notification;
import com.systemdesign.blobupload.model.UploadRequest;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.storage.BlobStorageClient;
import com.systemdesign.blobupload.util.BlobNameGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Notification Service - Uploads text/log files to the 'notifications' container
 * 
 * This service handles notification logs and audit trails in plain text format.
 * Use case: Notification delivery logs, audit trails, system logs
 */
@Service
@Slf4j
public class NotificationUploadService extends AbstractFileUploadService {

    private static final String SERVICE_NAME = "notifications";
    private static final String CONTENT_TYPE = "text/plain";
    private static final String FILE_EXTENSION = "log";
    
    @Value("${azure.storage.containers.notifications:notifications}")
    private String containerName;

    public NotificationUploadService(BlobStorageClient blobStorageClient,
                                     BlobNameGenerator blobNameGenerator,
                                     MeterRegistry meterRegistry) {
        super(blobStorageClient, blobNameGenerator, meterRegistry);
    }

    @Override
    public UploadResponse uploadSampleFile() {
        log.info("Generating sample notification log file");
        
        // Generate a mix of successful and failed notifications
        List<Notification> notifications = new ArrayList<>();
        
        // Add successful notifications
        IntStream.range(0, 8)
                .forEach(i -> notifications.add(Notification.generateSample()));
        
        // Add some failed notifications
        IntStream.range(0, 2)
                .forEach(i -> notifications.add(Notification.generateFailedSample()));
        
        // Shuffle for realistic mix
        Collections.shuffle(notifications);
        
        // Build log content
        StringBuilder logBuilder = new StringBuilder();
        
        // Add header
        logBuilder.append("================================================================================\n");
        logBuilder.append("NOTIFICATION SERVICE LOG\n");
        logBuilder.append("Generated: ").append(LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        logBuilder.append("Total Entries: ").append(notifications.size()).append("\n");
        logBuilder.append("================================================================================\n\n");
        
        // Add notification entries
        for (Notification notification : notifications) {
            logBuilder.append(notification.toLogEntry()).append("\n\n");
        }
        
        // Add summary
        long successCount = notifications.stream()
                .filter(n -> n.getStatus() == Notification.NotificationStatus.DELIVERED)
                .count();
        long failedCount = notifications.stream()
                .filter(n -> n.getStatus() == Notification.NotificationStatus.FAILED)
                .count();
        
        logBuilder.append("\n================================================================================\n");
        logBuilder.append("SUMMARY\n");
        logBuilder.append(String.format("Delivered: %d | Failed: %d | Other: %d%n", 
                successCount, failedCount, notifications.size() - successCount - failedCount));
        logBuilder.append("================================================================================\n");
        
        byte[] logData = logBuilder.toString().getBytes(StandardCharsets.UTF_8);
        
        log.debug("Generated notification log with {} entries, size: {} bytes", 
                notifications.size(), logData.length);
        
        return uploadFile(logData, CONTENT_TYPE, null);
    }

    @Override
    protected UploadRequest createSampleUploadRequest() {
        // Generate a smaller log for batch uploads
        List<Notification> notifications = IntStream.range(0, 5)
                .mapToObj(i -> Notification.generateSample())
                .collect(Collectors.toList());
        
        StringBuilder logBuilder = new StringBuilder();
        logBuilder.append("--- Notification Batch Log ---\n");
        logBuilder.append("Timestamp: ").append(LocalDateTime.now()).append("\n\n");
        
        for (Notification notification : notifications) {
            logBuilder.append(notification.toLogEntry()).append("\n");
        }
        
        byte[] logData = logBuilder.toString().getBytes(StandardCharsets.UTF_8);
        String blobName = blobNameGenerator.generate(SERVICE_NAME, FILE_EXTENSION);
        
        Map<String, String> metadata = new HashMap<>();
        metadata.put("entryCount", String.valueOf(notifications.size()));
        metadata.put("logType", "notification-audit");
        
        return UploadRequest.builder()
                .serviceName(SERVICE_NAME)
                .contentType(CONTENT_TYPE)
                .data(logData)
                .originalFilename(blobName)
                .metadata(metadata)
                .build();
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
     * Upload a list of notifications as a log file
     *
     * @param notifications List of notifications
     * @return UploadResponse
     */
    public UploadResponse uploadNotificationLog(List<Notification> notifications) {
        StringBuilder logBuilder = new StringBuilder();
        
        for (Notification notification : notifications) {
            logBuilder.append(notification.toLogEntry()).append("\n\n");
        }
        
        byte[] logData = logBuilder.toString().getBytes(StandardCharsets.UTF_8);
        
        log.info("Uploading notification log with {} entries", notifications.size());
        
        return uploadFile(logData, CONTENT_TYPE, null);
    }
    
    /**
     * Upload hourly notification summary
     *
     * @param notificationCount Number of notifications to simulate
     * @return UploadResponse
     */
    public UploadResponse uploadHourlySummary(int notificationCount) {
        log.info("Generating hourly notification summary with {} entries", notificationCount);
        
        List<Notification> notifications = new ArrayList<>();
        
        // 90% successful
        int successCount = (int) (notificationCount * 0.9);
        IntStream.range(0, successCount)
                .forEach(i -> notifications.add(Notification.generateSample()));
        
        // 10% failed
        IntStream.range(0, notificationCount - successCount)
                .forEach(i -> notifications.add(Notification.generateFailedSample()));
        
        Collections.shuffle(notifications);
        
        return uploadNotificationLog(notifications);
    }
}

