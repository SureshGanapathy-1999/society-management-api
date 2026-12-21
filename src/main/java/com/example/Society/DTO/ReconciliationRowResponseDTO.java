package com.example.Society.DTO;

import com.example.Society.Config.ReconciliationRowStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class ReconciliationRowResponseDTO {

    private Long id;
    private Integer rowNumber;
    private String transactionReference;
    private LocalDate transactionDate;
    private BigDecimal statementAmount;
    private String description;
    private ReconciliationRowStatus status;
    private Long matchedPaymentId;
    private Long createdPaymentId;
    private BigDecimal matchedPaymentAmount;
    private String resolutionReason;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
}
