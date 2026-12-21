package com.example.Society.DTO;

import com.example.Society.Config.ExpenseApprovalStatus;
import com.example.Society.Config.PaymentMode;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ExpenseResponseDTO {
    private Long id;
    private Long societyId;
    private String societyName;
    private String expenseName;
    private String category;
    private Double amount;
    private LocalDateTime expenseDate;
    private String paidTo;
    private String description;
    private PaymentMode paymentMode;
    private ExpenseApprovalStatus approvalStatus;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private String rejectionReason;
    private LocalDateTime createdAt;
}
