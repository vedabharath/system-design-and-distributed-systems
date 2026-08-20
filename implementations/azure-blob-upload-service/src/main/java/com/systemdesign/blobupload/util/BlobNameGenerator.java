package com.systemdesign.blobupload.util;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Blob Name Generator Utility
 * 
 * Generates consistent, organized blob names following the pattern:
 * yyyy/MM/dd/service-timestamp-uuid.ext
 * 
 * Benefits of this naming convention:
 * 1. Date-based organization enables efficient lifecycle management
 * 2. Timestamp provides chronological ordering
 * 3. UUID ensures uniqueness even with parallel uploads
 * 4. Service prefix helps identify data source
 * 5. Virtual folder structure improves navigation and querying
 */
@Component
public class BlobNameGenerator {

    private static final DateTimeFormatter DATE_PATH_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final DateTimeFormatter TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("HHmmssSSS");

    /**
     * Generate a blob name with date-based path structure
     *
     * @param serviceName Service identifier (e.g., "orders", "payments")
     * @param extension   File extension (e.g., "json", "csv", "log")
     * @return Full blob name with path
     */
    public String generate(String serviceName, String extension) {
        LocalDate today = LocalDate.now();
        String datePath = today.format(DATE_PATH_FORMATTER);
        String timestamp = java.time.LocalTime.now().format(TIMESTAMP_FORMATTER);
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        
        return String.format("%s/%s-%s-%s.%s", 
                datePath, serviceName, timestamp, uuid, extension);
    }

    /**
     * Generate a blob name with custom date
     *
     * @param serviceName Service identifier
     * @param extension   File extension
     * @param date        Custom date for path
     * @return Full blob name with path
     */
    public String generate(String serviceName, String extension, LocalDate date) {
        String datePath = date.format(DATE_PATH_FORMATTER);
        String timestamp = java.time.LocalTime.now().format(TIMESTAMP_FORMATTER);
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        
        return String.format("%s/%s-%s-%s.%s", 
                datePath, serviceName, timestamp, uuid, extension);
    }

    /**
     * Generate a blob name with additional prefix for sub-categorization
     *
     * @param serviceName Service identifier
     * @param subCategory Sub-category (e.g., "daily-report", "hourly-summary")
     * @param extension   File extension
     * @return Full blob name with path
     */
    public String generateWithCategory(String serviceName, String subCategory, String extension) {
        LocalDate today = LocalDate.now();
        String datePath = today.format(DATE_PATH_FORMATTER);
        String timestamp = java.time.LocalTime.now().format(TIMESTAMP_FORMATTER);
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        
        return String.format("%s/%s/%s-%s-%s.%s", 
                datePath, subCategory, serviceName, timestamp, uuid, extension);
    }

    /**
     * Generate a blob name for batch uploads with batch ID
     *
     * @param serviceName Service identifier
     * @param batchId     Batch identifier
     * @param index       Index within batch
     * @param extension   File extension
     * @return Full blob name with path
     */
    public String generateForBatch(String serviceName, String batchId, int index, String extension) {
        LocalDate today = LocalDate.now();
        String datePath = today.format(DATE_PATH_FORMATTER);
        
        return String.format("%s/batch-%s/%s-%04d.%s", 
                datePath, batchId, serviceName, index, extension);
    }

    /**
     * Parse the date from a blob name
     *
     * @param blobName Full blob name
     * @return LocalDate extracted from path
     */
    public LocalDate parseDateFromBlobName(String blobName) {
        String datePart = blobName.substring(0, 10); // yyyy/MM/dd
        return LocalDate.parse(datePart, DATE_PATH_FORMATTER);
    }
}

