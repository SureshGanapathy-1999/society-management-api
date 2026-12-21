package com.example.Society.DTO;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class PaymentReceiptResponseDTO {
    private Long id;
    private String receiptNumber;
    private Long paymentId;
    private Long allocationId;
    private Long flatId;
    private String flatNumber;
    private String societyName;
    private String wingName;
    private String billNumber;
    private Integer billMonth;
    private Integer billYear;
    private BigDecimal amount;
    private LocalDateTime paymentDate;
    private LocalDateTime issuedAt;
    private String paymentMode;
    private String transactionReference;
}
