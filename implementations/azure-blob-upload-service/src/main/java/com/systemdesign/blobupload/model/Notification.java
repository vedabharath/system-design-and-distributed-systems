package com.systemdesign.blobupload.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Notification model for generating sample log files
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {
    
    private String notificationId;
    private String userId;
    private String recipientEmail;
    private String recipientPhone;
    private NotificationType type;
    private NotificationChannel channel;
    private NotificationStatus status;
    private String subject;
    private String message;
    private String templateId;
    private LocalDateTime createdAt;
    private LocalDateTime sentAt;
    private LocalDateTime deliveredAt;
    private int retryCount;
    private String errorMessage;
    private String providerMessageId;
    
    public enum NotificationType {
        ORDER_CONFIRMATION,
        PAYMENT_RECEIPT,
        SHIPPING_UPDATE,
        DELIVERY_CONFIRMATION,
        PASSWORD_RESET,
        PROMOTIONAL,
        SYSTEM_ALERT
    }
    
    public enum NotificationChannel {
        EMAIL,
        SMS,
        PUSH,
        IN_APP
    }
    
    public enum NotificationStatus {
        PENDING,
        SENT,
        DELIVERED,
        FAILED,
        BOUNCED
    }
    
    private static final DateTimeFormatter LOG_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    
    /**
     * Convert notification to log format
     */
    public String toLogEntry() {
        StringBuilder sb = new StringBuilder();
        String timestamp = createdAt.format(LOG_FORMAT);
        
        sb.append(String.format("[%s] [%s] [%s]%n", timestamp, status, notificationId));
        sb.append(String.format("  Type: %s | Channel: %s%n", type, channel));
        sb.append(String.format("  User: %s%n", userId));
        
        if (channel == NotificationChannel.EMAIL) {
            sb.append(String.format("  Recipient: %s%n", recipientEmail));
            sb.append(String.format("  Subject: %s%n", subject));
        } else if (channel == NotificationChannel.SMS) {
            sb.append(String.format("  Phone: %s%n", recipientPhone));
        }
        
        sb.append(String.format("  Template: %s%n", templateId));
        
        if (sentAt != null) {
            sb.append(String.format("  Sent At: %s%n", sentAt.format(LOG_FORMAT)));
        }
        if (deliveredAt != null) {
            sb.append(String.format("  Delivered At: %s%n", deliveredAt.format(LOG_FORMAT)));
        }
        if (providerMessageId != null) {
            sb.append(String.format("  Provider ID: %s%n", providerMessageId));
        }
        if (status == NotificationStatus.FAILED && errorMessage != null) {
            sb.append(String.format("  ERROR: %s%n", errorMessage));
            sb.append(String.format("  Retry Count: %d%n", retryCount));
        }
        
        sb.append("---");
        
        return sb.toString();
    }
    
    /**
     * Generate a sample notification for testing
     */
    public static Notification generateSample() {
        LocalDateTime now = LocalDateTime.now();
        
        return Notification.builder()
                .notificationId("NOTIF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .userId("USER-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .recipientEmail("customer@example.com")
                .recipientPhone("+1-555-0123")
                .type(NotificationType.ORDER_CONFIRMATION)
                .channel(NotificationChannel.EMAIL)
                .status(NotificationStatus.DELIVERED)
                .subject("Your order has been confirmed!")
                .message("Thank you for your order. Your order number is ORD-12345.")
                .templateId("TPL-ORDER-CONFIRM-001")
                .createdAt(now.minusMinutes(5))
                .sentAt(now.minusMinutes(4))
                .deliveredAt(now.minusMinutes(3))
                .retryCount(0)
                .providerMessageId("MSG-" + UUID.randomUUID().toString())
                .build();
    }
    
    /**
     * Generate a sample failed notification
     */
    public static Notification generateFailedSample() {
        LocalDateTime now = LocalDateTime.now();
        
        return Notification.builder()
                .notificationId("NOTIF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .userId("USER-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .recipientEmail("invalid-email@")
                .type(NotificationType.PASSWORD_RESET)
                .channel(NotificationChannel.EMAIL)
                .status(NotificationStatus.FAILED)
                .subject("Reset your password")
                .templateId("TPL-PWD-RESET-001")
                .createdAt(now.minusMinutes(10))
                .sentAt(now.minusMinutes(9))
                .retryCount(3)
                .errorMessage("Invalid email address format")
                .build();
    }
}

