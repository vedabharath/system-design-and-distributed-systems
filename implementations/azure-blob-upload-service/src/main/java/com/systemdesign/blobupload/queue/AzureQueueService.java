package com.systemdesign.blobupload.queue;

import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;
import com.azure.storage.queue.models.SendMessageResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesign.blobupload.model.UploadRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Base64;

/**
 * Azure Queue Service for Async Upload Processing
 * 
 * This component enables asynchronous file upload processing by:
 * 1. Accepting upload requests via REST API
 * 2. Queuing them to Azure Queue Storage
 * 3. Processing them asynchronously by worker processes
 * 
 * Benefits:
 * - Decouples request acceptance from processing
 * - Handles burst traffic gracefully
 * - Enables retry processing for failed uploads
 * - Supports distributed processing across multiple workers
 * 
 * Enable by setting: azure.queue.enabled=true
 */
@Component
@ConditionalOnProperty(name = "azure.queue.enabled", havingValue = "true")
@Slf4j
public class AzureQueueService {

    private final QueueClient queueClient;
    private final ObjectMapper objectMapper;

    @Value("${azure.queue.name:upload-queue}")
    private String queueName;

    @Value("${azure.queue.visibility-timeout-seconds:300}")
    private int visibilityTimeout;

    @Value("${azure.queue.message-ttl-seconds:86400}")
    private int messageTtl;

    public AzureQueueService(
            @Value("${azure.storage.connection-string}") String connectionString,
            ObjectMapper objectMapper) {
        
        this.objectMapper = objectMapper;
        
        this.queueClient = new QueueClientBuilder()
                .connectionString(connectionString)
                .queueName(queueName)
                .buildClient();
        
        // Ensure queue exists
        queueClient.createIfNotExists();
        
        log.info("Azure Queue Service initialized for queue: {}", queueName);
    }

    /**
     * Queue an upload request for async processing
     *
     * @param request The upload request to queue
     * @return Queue message ID
     */
    public String queueUploadRequest(UploadRequest request) {
        try {
            // Serialize request to JSON
            String messageContent = objectMapper.writeValueAsString(request);
            
            // Base64 encode for Azure Queue (required for non-ASCII content)
            String encodedMessage = Base64.getEncoder().encodeToString(messageContent.getBytes());
            
            // Send to queue
            SendMessageResult result = queueClient.sendMessage(encodedMessage);
            
            log.info("Upload request queued - MessageId: {}, Service: {}", 
                    result.getMessageId(), request.getServiceName());
            
            return result.getMessageId();
            
        } catch (Exception e) {
            log.error("Failed to queue upload request", e);
            throw new RuntimeException("Failed to queue upload request", e);
        }
    }

    /**
     * Queue a batch of upload requests
     *
     * @param requests List of upload requests
     * @return Number of successfully queued messages
     */
    public int queueBatchUploadRequests(java.util.List<UploadRequest> requests) {
        int successCount = 0;
        
        for (UploadRequest request : requests) {
            try {
                queueUploadRequest(request);
                successCount++;
            } catch (Exception e) {
                log.error("Failed to queue request: {}", e.getMessage());
            }
        }
        
        log.info("Batch queuing completed - Success: {}/{}", successCount, requests.size());
        return successCount;
    }

    /**
     * Get the approximate message count in the queue
     *
     * @return Number of messages in queue
     */
    public int getQueueDepth() {
        return queueClient.getProperties().getApproximateMessagesCount();
    }

    /**
     * Peek at the next message without removing it
     *
     * @return The next message or null if queue is empty
     */
    public String peekNextMessage() {
        var message = queueClient.peekMessage();
        if (message != null) {
            String decoded = new String(Base64.getDecoder().decode(message.getBody().toString()));
            return decoded;
        }
        return null;
    }

    /**
     * Clear all messages from the queue (use with caution)
     */
    public void clearQueue() {
        queueClient.clearMessages();
        log.warn("Queue {} has been cleared", queueName);
    }
}

