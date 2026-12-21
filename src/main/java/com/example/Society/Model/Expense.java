package com.example.Society.Model;

import com.example.Society.Config.ExpenseApprovalStatus;
import com.example.Society.Config.PaymentMode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter

@Entity
@Table(name = "expense")
public class Expense extends BaseModel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_id", nullable = false)
    private Society society;

    private String expenseName;
    private String category;
    private Double amount;
    private LocalDateTime expenseDate;
    private String paidTo;
    private String description;
    private String approvedBy;

    @Enumerated(EnumType.STRING)
    private PaymentMode paymentMode;

    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    private ExpenseApprovalStatus approvalStatus;

    private LocalDateTime approvedAt;

    private String rejectionReason;

    public void prePersist() {
        createdAt = LocalDateTime.now();
    }
}

