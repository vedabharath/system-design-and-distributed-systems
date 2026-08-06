package com.systemdesign.blobupload.service;

import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.storage.BlobStorageClient;
import com.systemdesign.blobupload.util.BlobNameGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderUploadServiceTest {

    @Mock
    private BlobStorageClient blobStorageClient;

    private BlobNameGenerator blobNameGenerator;
    private MeterRegistry meterRegistry;
    private OrderUploadService orderUploadService;

    @BeforeEach
    void setUp() {
        blobNameGenerator = new BlobNameGenerator();
        meterRegistry = new SimpleMeterRegistry();
        orderUploadService = new OrderUploadService(blobStorageClient, blobNameGenerator, meterRegistry);
    }

    @Test
    void uploadSampleFile_shouldGenerateAndUploadOrder() {
        // Arrange
        UploadResponse expectedResponse = UploadResponse.success(
                "test-upload-id",
                "https://storage.blob.core.windows.net/orders/test.json",
                "2024/06/15/orders-test.json",
                "orders",
                1024L,
                "application/json",
                "abc123",
                100L
        );

        when(blobStorageClient.upload(anyString(), any(byte[].class), anyString(), anyString()))
                .thenReturn(expectedResponse);

        // Act
        UploadResponse response = orderUploadService.uploadSampleFile();

        // Assert
        assertNotNull(response);
        assertEquals(UploadResponse.UploadStatus.SUCCESS, response.getStatus());
        verify(blobStorageClient, times(1)).upload(
                eq("orders"),
                any(byte[].class),
                eq("application/json"),
                anyString()
        );
    }

    @Test
    void getServiceName_shouldReturnOrders() {
        assertEquals("orders", orderUploadService.getServiceName());
    }

    @Test
    void getContainerName_shouldReturnOrdersContainer() {
        // Default value when not configured
        assertNotNull(orderUploadService.getContainerName());
    }
}

