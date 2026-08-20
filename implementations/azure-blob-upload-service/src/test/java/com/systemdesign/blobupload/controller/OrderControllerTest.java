package com.systemdesign.blobupload.controller;

import com.systemdesign.blobupload.model.BatchUploadResponse;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.service.OrderUploadService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderUploadService orderUploadService;

    @Test
    void uploadSampleOrder_shouldReturnSuccess() throws Exception {
        // Arrange
        UploadResponse response = UploadResponse.success(
                "test-upload-id",
                "https://storage.blob.core.windows.net/orders/test.json",
                "2024/06/15/orders-test.json",
                "orders",
                1024L,
                "application/json",
                "abc123",
                100L
        );

        when(orderUploadService.uploadSampleFile()).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/v1/orders/upload"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.uploadId").value("test-upload-id"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.containerName").value("orders"));
    }

    @Test
    void uploadSampleOrder_shouldReturnErrorOnFailure() throws Exception {
        // Arrange
        UploadResponse response = UploadResponse.failure("test-id", "Upload failed");
        when(orderUploadService.uploadSampleFile()).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/v1/orders/upload"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorMessage").value("Upload failed"));
    }

    @Test
    void uploadBatchOrders_shouldReturnBatchResponse() throws Exception {
        // Arrange
        BatchUploadResponse response = BatchUploadResponse.builder()
                .batchId("batch-123")
                .totalFiles(10)
                .successCount(10)
                .failedCount(0)
                .status(BatchUploadResponse.BatchStatus.COMPLETED)
                .startedAt(Instant.now())
                .completedAt(Instant.now())
                .totalDurationMs(500L)
                .averageFilesPerSecond(20.0)
                .results(List.of())
                .build();

        when(orderUploadService.uploadBatchSampleFiles(anyInt())).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/v1/orders/upload/batch")
                        .param("count", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batchId").value("batch-123"))
                .andExpect(jsonPath("$.totalFiles").value(10))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void uploadBatchOrders_shouldRejectInvalidCount() throws Exception {
        // Act & Assert - count too high
        mockMvc.perform(post("/api/v1/orders/upload/batch")
                        .param("count", "2000"))
                .andExpect(status().isBadRequest());

        // Act & Assert - count too low
        mockMvc.perform(post("/api/v1/orders/upload/batch")
                        .param("count", "0"))
                .andExpect(status().isBadRequest());
    }
}

