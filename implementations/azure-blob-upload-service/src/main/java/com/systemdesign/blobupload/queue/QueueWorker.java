package com.systemdesign.blobupload.queue;

import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;
import com.azure.storage.queue.models.QueueMessageItem;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesign.blobupload.model.UploadRequest;
import com.systemdesign.blobupload.model.UploadResponse;
import com.systemdesign.blobupload.storage.BlobStorageClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Base64;

/**
 * Azure Queue Worker for Processing Upload Requests
 * 
 * This worker polls the Azure Queue for upload requests and processes them.
 * It provides:
 * - Automatic polling at configurable intervals
 * - Retry handling for failed uploads
 * - Dead letter handling for permanently failed messages
 * - Metrics for monitoring processing rate
 * 
 * Enable by setting: azure.queue.enabled=true
 */
@Component
@ConditionalOnProperty(name = "azure.queue.enabled", havingValue = "true")
@Slf4j
public class QueueWorker {

    private final QueueClient queueClient;
    private final ObjectMapper objectMapper;
    private final BlobStorageClient blobStorageClient;

    @Value("${azure.queue.name:upload-queue}")
    private String queueName;

    @Value("${azure.queue.batch-size:10}")
    private int batchSize;

    @Value("${azure.queue.visibility-timeout-seconds:300}")
    private int visibilityTimeout;

    public QueueWorker(
            @Value("${azure.storage.connection-string}") String connectionString,
            ObjectMapper objectMapper,
            BlobStorageClient blobStorageClient) {
        
        this.objectMapper = objectMapper;
        this.blobStorageClient = blobStorageClient;
        
        this.queueClient = new QueueClientBuilder()
                .connectionString(connectionString)
                .queueName(queueName)
                .buildClient();
        
        log.info("Queue Worker initialized for queue: {}", queueName);
    }

    /**
     * Poll queue and process messages
     * Runs every 5 seconds by default
     */
    @Scheduled(fixedDelayString = "${azure.queue.poll-interval-ms:5000}")
    public void processQueue() {
        try {
            // Receive batch of messages
            var messages = queueClient.receiveMessages(batchSize, 
                    java.time.Duration.ofSeconds(visibilityTimeout), 
                    java.time.Duration.ofSeconds(30));
            
            for (QueueMessageItem message : messages) {
                processMessage(message);
            }
            
        } catch (Exception e) {
            log.error("Error processing queue: {}", e.getMessage(), e);
        }
    }

    /**
     * Process a single queue message
     */
    private void processMessage(QueueMessageItem message) {
        String messageId = message.getMessageId();
        
        try {
            // Decode and deserialize the message
            String decodedContent = new String(Base64.getDecoder().decode(message.getBody().toString()));
            UploadRequest request = objectMapper.readValue(decodedContent, UploadRequest.class);
            
            log.info("Processing queued upload - MessageId: {}, Service: {}", 
                    messageId, request.getServiceName());
            
            // Determine container based on service
            String containerName = determineContainer(request.getServiceName());
            
            // Perform the upload
            UploadResponse response = blobStorageClient.upload(containerName, request);
            
            if (response.getStatus() == UploadResponse.UploadStatus.SUCCESS) {
                // Delete message from queue on success
                queueClient.deleteMessage(messageId, message.getPopReceipt());
                log.info("Successfully processed upload - MessageId: {}, BlobUrl: {}", 
                        messageId, response.getBlobUrl());
            } else {
                // Let message become visible again for retry
                log.warn("Upload failed, will retry - MessageId: {}, Error: {}", 
                        messageId, response.getErrorMessage());
                
                // Check if max retries exceeded
                if (message.getDequeueCount() >= 5) {
                    log.error("Max retries exceeded for message: {}, moving to dead letter", messageId);
                    moveToDeadLetter(message, response.getErrorMessage());
                }
            }
            
        } catch (Exception e) {
            log.error("Error processing message: {} - {}", messageId, e.getMessage(), e);
            
            // Check if max retries exceeded
            if (message.getDequeueCount() >= 5) {
                log.error("Max retries exceeded for message: {}, moving to dead letter", messageId);
                moveToDeadLetter(message, e.getMessage());
            }
        }
    }

    /**
     * Move failed message to dead letter queue
     */
    private void moveToDeadLetter(QueueMessageItem message, String errorReason) {
        try {
            // Create dead letter queue client
            QueueClient deadLetterQueue = new QueueClientBuilder()
                    .connectionString(queueClient.getQueueUrl().replace(queueName, queueName + "-deadletter"))
                    .queueName(queueName + "-deadletter")
                    .buildClient();
            
            deadLetterQueue.createIfNotExists();
            
            // Add error info to message
            String deadLetterMessage = String.format("{\"originalMessage\":%s,\"error\":\"%s\",\"dequeueCount\":%d}", 
                    message.getBody(), errorReason, message.getDequeueCount());
            
            deadLetterQueue.sendMessage(Base64.getEncoder().encodeToString(deadLetterMessage.getBytes()));
            
            // Delete from original queue
            queueClient.deleteMessage(message.getMessageId(), message.getPopReceipt());
            
            log.info("Message moved to dead letter queue: {}", message.getMessageId());
            
        } catch (Exception e) {
            log.error("Failed to move message to dead letter queue: {}", e.getMessage());
        }
    }

    /**
     * Determine container name based on service
     */
    private String determineContainer(String serviceName) {
        return switch (serviceName.toLowerCase()) {
            case "orders" -> "orders";
            case "payments" -> "payments";
            case "notifications" -> "notifications";
            default -> "general";
        };
    }
}

