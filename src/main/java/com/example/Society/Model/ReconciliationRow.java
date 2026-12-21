package com.example.Society.Model;

import com.example.Society.Config.ReconciliationRowStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(
        name = "reconciliation_row",
        indexes = {
                @Index(name = "idx_recon_row_reference", columnList = "transaction_reference"),
                @Index(name = "idx_recon_row_status", columnList = "status")
        }
)
public class ReconciliationRow extends BaseModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private ReconciliationBatch batch;

    @Column(nullable = false)
    private Integer rowNumber;

    @Column(name = "transaction_reference", length = 100)
    private String transactionReference;

    private LocalDate transactionDate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ReconciliationRowStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "matched_payment_id")
    private Payment matchedPayment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_payment_id")
    private Payment createdPayment;

    @Column(length = 500)
    private String resolutionReason;

    private String resolvedBy;

    private LocalDateTime resolvedAt;
}
