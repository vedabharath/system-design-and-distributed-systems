package com.systemdesign.blobupload.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Payment model for generating sample CSV files
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payment {
    
    private String paymentId;
    private String orderId;
    private String customerId;
    
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime paymentDate;
    
    private BigDecimal amount;
    private String currency;
    private PaymentMethod paymentMethod;
    private PaymentStatus status;
    private String transactionReference;
    private String gatewayResponse;
    private String cardType;
    private String cardLastFour;
    private String billingCountry;
    private BigDecimal processingFee;
    private BigDecimal netAmount;
    
    public enum PaymentMethod {
        CREDIT_CARD,
        DEBIT_CARD,
        PAYPAL,
        BANK_TRANSFER,
        APPLE_PAY,
        GOOGLE_PAY
    }
    
    public enum PaymentStatus {
        PENDING,
        AUTHORIZED,
        CAPTURED,
        SETTLED,
        REFUNDED,
        FAILED,
        CANCELLED
    }
    
    /**
     * Generate CSV header row
     */
    public static String getCsvHeader() {
        return "payment_id,order_id,customer_id,payment_date,amount,currency,payment_method," +
               "status,transaction_reference,gateway_response,card_type,card_last_four," +
               "billing_country,processing_fee,net_amount";
    }
    
    /**
     * Convert payment to CSV row
     */
    public String toCsvRow() {
        return String.join(",",
                paymentId,
                orderId,
                customerId,
                paymentDate.toString(),
                amount.toString(),
                currency,
                paymentMethod.name(),
                status.name(),
                transactionReference,
                gatewayResponse,
                cardType != null ? cardType : "",
                cardLastFour != null ? cardLastFour : "",
                billingCountry,
                processingFee.toString(),
                netAmount.toString()
        );
    }
    
    /**
     * Generate a sample payment for testing
     */
    public static Payment generateSample() {
        BigDecimal amount = new BigDecimal("113.98");
        BigDecimal fee = amount.multiply(new BigDecimal("0.029")).add(new BigDecimal("0.30"));
        
        return Payment.builder()
                .paymentId("PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .orderId("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .customerId("CUST-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .paymentDate(LocalDateTime.now())
                .amount(amount)
                .currency("USD")
                .paymentMethod(PaymentMethod.CREDIT_CARD)
                .status(PaymentStatus.CAPTURED)
                .transactionReference("TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .gatewayResponse("APPROVED")
                .cardType("VISA")
                .cardLastFour("4242")
                .billingCountry("USA")
                .processingFee(fee.setScale(2, java.math.RoundingMode.HALF_UP))
                .netAmount(amount.subtract(fee).setScale(2, java.math.RoundingMode.HALF_UP))
                .build();
    }
}

