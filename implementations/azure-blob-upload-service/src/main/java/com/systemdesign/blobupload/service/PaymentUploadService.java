package com.systemdesign.blobupload.service;

import com.systemdesign.blobupload.model.Payment;
import com.systemdesign.blobupload.model.UploadRequest;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.storage.BlobStorageClient;
import com.systemdesign.blobupload.util.BlobNameGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Payment Service - Uploads CSV files to the 'payments' container
 * 
 * This service handles payment data uploads in CSV format.
 * Use case: Daily payment reconciliation, transaction logs, financial reports
 */
@Service
@Slf4j
public class PaymentUploadService extends AbstractFileUploadService {

    private static final String SERVICE_NAME = "payments";
    private static final String CONTENT_TYPE = "text/csv";
    private static final String FILE_EXTENSION = "csv";
    
    @Value("${azure.storage.containers.payments:payments}")
    private String containerName;

    public PaymentUploadService(BlobStorageClient blobStorageClient,
                                BlobNameGenerator blobNameGenerator,
                                MeterRegistry meterRegistry) {
        super(blobStorageClient, blobNameGenerator, meterRegistry);
    }

    @Override
    public UploadResponse uploadSampleFile() {
        log.info("Generating sample payment CSV file");
        
        // Generate multiple payments for a realistic CSV
        int recordCount = 10;
        List<Payment> payments = IntStream.range(0, recordCount)
                .mapToObj(i -> Payment.generateSample())
                .collect(Collectors.toList());
        
        StringBuilder csvBuilder = new StringBuilder();
        
        // Add header
        csvBuilder.append(Payment.getCsvHeader()).append("\n");
        
        // Add data rows
        for (Payment payment : payments) {
            csvBuilder.append(payment.toCsvRow()).append("\n");
        }
        
        byte[] csvData = csvBuilder.toString().getBytes(StandardCharsets.UTF_8);
        
        log.debug("Generated CSV with {} payment records, size: {} bytes", 
                recordCount, csvData.length);
        
        return uploadFile(csvData, CONTENT_TYPE, null);
    }

    @Override
    protected UploadRequest createSampleUploadRequest() {
        // Generate multiple payments for batch
        int recordCount = 5;
        List<Payment> payments = IntStream.range(0, recordCount)
                .mapToObj(i -> Payment.generateSample())
                .collect(Collectors.toList());
        
        StringBuilder csvBuilder = new StringBuilder();
        csvBuilder.append(Payment.getCsvHeader()).append("\n");
        for (Payment payment : payments) {
            csvBuilder.append(payment.toCsvRow()).append("\n");
        }
        
        byte[] csvData = csvBuilder.toString().getBytes(StandardCharsets.UTF_8);
        String blobName = blobNameGenerator.generate(SERVICE_NAME, FILE_EXTENSION);
        
        Map<String, String> metadata = new HashMap<>();
        metadata.put("recordCount", String.valueOf(recordCount));
        metadata.put("fileType", "payment-transactions");
        
        return UploadRequest.builder()
                .serviceName(SERVICE_NAME)
                .contentType(CONTENT_TYPE)
                .data(csvData)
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
     * Upload multiple payments as a single CSV file
     *
     * @param payments List of payments to upload
     * @return UploadResponse
     */
    public UploadResponse uploadPayments(List<Payment> payments) {
        StringBuilder csvBuilder = new StringBuilder();
        csvBuilder.append(Payment.getCsvHeader()).append("\n");
        
        for (Payment payment : payments) {
            csvBuilder.append(payment.toCsvRow()).append("\n");
        }
        
        byte[] csvData = csvBuilder.toString().getBytes(StandardCharsets.UTF_8);
        
        log.info("Uploading {} payment records as CSV", payments.size());
        
        return uploadFile(csvData, CONTENT_TYPE, null);
    }
    
    /**
     * Generate daily payment report (aggregated CSV with larger dataset)
     *
     * @param transactionCount Number of transactions to include
     * @return UploadResponse
     */
    public UploadResponse uploadDailyReport(int transactionCount) {
        log.info("Generating daily payment report with {} transactions", transactionCount);
        
        List<Payment> payments = IntStream.range(0, transactionCount)
                .mapToObj(i -> Payment.generateSample())
                .collect(Collectors.toList());
        
        return uploadPayments(payments);
    }
}

