package com.systemdesign.blobupload.controller;

import com.systemdesign.blobupload.model.BatchUploadResponse;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.service.PaymentUploadService;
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
 * Payment Upload REST Controller
 * 
 * Handles file uploads for the Payment Service.
 * All files are stored in the 'payments' container as CSV.
 */
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Slf4j
public class PaymentController {

    private final PaymentUploadService paymentUploadService;

    /**
     * Upload a sample payment file (generates payment data automatically)
     * 
     * POST /api/v1/payments/upload
     */
    @PostMapping("/upload")
    @Timed(value = "payment.upload", description = "Time taken to upload payment file")
    public ResponseEntity<UploadResponse> uploadSamplePayment() {
        log.info("Received request to upload sample payment CSV");
        
        UploadResponse response = paymentUploadService.uploadSampleFile();
        
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Upload a custom payment CSV file
     * 
     * POST /api/v1/payments/upload/file
     */
    @PostMapping(value = "/upload/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Timed(value = "payment.upload.file", description = "Time taken to upload custom payment file")
    public ResponseEntity<UploadResponse> uploadPaymentFile(
            @RequestParam("file") MultipartFile file) throws IOException {
        
        log.info("Received payment file upload - Name: {}, Size: {} bytes", 
                file.getOriginalFilename(), file.getSize());
        
        UploadResponse response = paymentUploadService.uploadFile(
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
     * Upload payment file asynchronously
     * 
     * POST /api/v1/payments/upload/async
     */
    @PostMapping("/upload/async")
    @Timed(value = "payment.upload.async", description = "Time to initiate async payment upload")
    public ResponseEntity<CompletableFuture<UploadResponse>> uploadSamplePaymentAsync() {
        log.info("Received async request to upload sample payment CSV");
        
        CompletableFuture<UploadResponse> future = CompletableFuture.supplyAsync(
                () -> paymentUploadService.uploadSampleFile()
        );
        
        return ResponseEntity.accepted().body(future);
    }

    /**
     * Batch upload multiple payment files
     * 
     * POST /api/v1/payments/upload/batch?count=100
     */
    @PostMapping("/upload/batch")
    @Timed(value = "payment.upload.batch", description = "Time taken for batch payment upload")
    public ResponseEntity<BatchUploadResponse> uploadBatchPayments(
            @RequestParam(value = "count", defaultValue = "10") int count) {
        
        log.info("Received batch upload request for {} payment files", count);
        
        if (count < 1 || count > 1000) {
            return ResponseEntity.badRequest().build();
        }
        
        BatchUploadResponse response = paymentUploadService.uploadBatchSampleFiles(count);
        
        return ResponseEntity.ok(response);
    }

    /**
     * Generate and upload daily payment report
     * 
     * POST /api/v1/payments/upload/daily-report?transactions=1000
     */
    @PostMapping("/upload/daily-report")
    @Timed(value = "payment.upload.daily-report", description = "Time taken for daily report upload")
    public ResponseEntity<UploadResponse> uploadDailyReport(
            @RequestParam(value = "transactions", defaultValue = "100") int transactionCount) {
        
        log.info("Generating daily payment report with {} transactions", transactionCount);
        
        if (transactionCount < 1 || transactionCount > 100000) {
            return ResponseEntity.badRequest().build();
        }
        
        UploadResponse response = paymentUploadService.uploadDailyReport(transactionCount);
        
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.internalServerError().body(response);
        }
    }
}

