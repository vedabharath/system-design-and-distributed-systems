package com.systemdesign.blobupload.controller;

import com.systemdesign.blobupload.model.BatchUploadResponse;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.service.OrderUploadService;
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
 * Order Upload REST Controller
 * 
 * Handles file uploads for the Order Service.
 * All files are stored in the 'orders' container as JSON.
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Slf4j
public class OrderController {

    private final OrderUploadService orderUploadService;

    /**
     * Upload a sample order file (generates order data automatically)
     * 
     * POST /api/v1/orders/upload
     */
    @PostMapping("/upload")
    @Timed(value = "order.upload", description = "Time taken to upload order file")
    public ResponseEntity<UploadResponse> uploadSampleOrder() {
        log.info("Received request to upload sample order");
        
        UploadResponse response = orderUploadService.uploadSampleFile();
        
        if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Upload a custom order file
     * 
     * POST /api/v1/orders/upload/file
     */
    @PostMapping(value = "/upload/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Timed(value = "order.upload.file", description = "Time taken to upload custom order file")
    public ResponseEntity<UploadResponse> uploadOrderFile(
            @RequestParam("file") MultipartFile file) throws IOException {
        
        log.info("Received order file upload - Name: {}, Size: {} bytes", 
                file.getOriginalFilename(), file.getSize());
        
        UploadResponse response = orderUploadService.uploadFile(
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
     * Upload order file asynchronously
     * 
     * POST /api/v1/orders/upload/async
     */
    @PostMapping("/upload/async")
    @Timed(value = "order.upload.async", description = "Time to initiate async order upload")
    public ResponseEntity<CompletableFuture<UploadResponse>> uploadSampleOrderAsync() {
        log.info("Received async request to upload sample order");
        
        CompletableFuture<UploadResponse> future = CompletableFuture.supplyAsync(
                () -> orderUploadService.uploadSampleFile()
        );
        
        return ResponseEntity.accepted().body(future);
    }

    /**
     * Batch upload multiple order files
     * 
     * POST /api/v1/orders/upload/batch?count=100
     */
    @PostMapping("/upload/batch")
    @Timed(value = "order.upload.batch", description = "Time taken for batch order upload")
    public ResponseEntity<BatchUploadResponse> uploadBatchOrders(
            @RequestParam(value = "count", defaultValue = "10") int count) {
        
        log.info("Received batch upload request for {} orders", count);
        
        if (count < 1 || count > 1000) {
            return ResponseEntity.badRequest().build();
        }
        
        BatchUploadResponse response = orderUploadService.uploadBatchSampleFiles(count);
        
        return ResponseEntity.ok(response);
    }
}

