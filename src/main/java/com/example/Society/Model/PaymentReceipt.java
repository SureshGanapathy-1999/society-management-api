package com.example.Society.Model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "payment_receipt",
       uniqueConstraints = {
           @UniqueConstraint(name = "uk_receipt_number", columnNames = "receipt_number"),
           @UniqueConstraint(name = "uk_receipt_allocation", columnNames = "payment_allocation_id")
       })
public class PaymentReceipt extends BaseModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "receipt_number", nullable = false, unique = true, length = 50)
    private String receiptNumber;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_allocation_id", nullable = false, unique = true)
    private PaymentAllocation paymentAllocation;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDateTime issuedAt;
}
