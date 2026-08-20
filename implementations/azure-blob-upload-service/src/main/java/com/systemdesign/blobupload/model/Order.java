package com.systemdesign.blobupload.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Order model for generating sample JSON files
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    
    private String orderId;
    private String customerId;
    private String customerName;
    private String customerEmail;
    
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime orderDate;
    
    private OrderStatus status;
    private BigDecimal subtotal;
    private BigDecimal tax;
    private BigDecimal shippingCost;
    private BigDecimal totalAmount;
    private String currency;
    
    private ShippingAddress shippingAddress;
    private List<OrderItem> items;
    private PaymentInfo paymentInfo;
    
    public enum OrderStatus {
        PENDING,
        CONFIRMED,
        PROCESSING,
        SHIPPED,
        DELIVERED,
        CANCELLED
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItem {
        private String itemId;
        private String productId;
        private String productName;
        private int quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalPrice;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ShippingAddress {
        private String street;
        private String city;
        private String state;
        private String zipCode;
        private String country;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentInfo {
        private String paymentMethod;
        private String transactionId;
        private String last4Digits;
    }
    
    /**
     * Generate a sample order for testing
     */
    public static Order generateSample() {
        String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        
        return Order.builder()
                .orderId(orderId)
                .customerId("CUST-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .customerName("John Doe")
                .customerEmail("john.doe@example.com")
                .orderDate(LocalDateTime.now())
                .status(OrderStatus.CONFIRMED)
                .subtotal(new BigDecimal("99.99"))
                .tax(new BigDecimal("8.00"))
                .shippingCost(new BigDecimal("5.99"))
                .totalAmount(new BigDecimal("113.98"))
                .currency("USD")
                .shippingAddress(ShippingAddress.builder()
                        .street("123 Main Street")
                        .city("Seattle")
                        .state("WA")
                        .zipCode("98101")
                        .country("USA")
                        .build())
                .items(List.of(
                        OrderItem.builder()
                                .itemId("ITEM-001")
                                .productId("PROD-ABC123")
                                .productName("Wireless Keyboard")
                                .quantity(1)
                                .unitPrice(new BigDecimal("49.99"))
                                .totalPrice(new BigDecimal("49.99"))
                                .build(),
                        OrderItem.builder()
                                .itemId("ITEM-002")
                                .productId("PROD-DEF456")
                                .productName("USB Mouse")
                                .quantity(2)
                                .unitPrice(new BigDecimal("25.00"))
                                .totalPrice(new BigDecimal("50.00"))
                                .build()
                ))
                .paymentInfo(PaymentInfo.builder()
                        .paymentMethod("CREDIT_CARD")
                        .transactionId("TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                        .last4Digits("4242")
                        .build())
                .build();
    }
}

