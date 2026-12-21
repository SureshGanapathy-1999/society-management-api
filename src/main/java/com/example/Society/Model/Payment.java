package com.example.Society.Model;

import com.example.Society.Config.PaymentMode;
import com.example.Society.Config.PaymentStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_transaction_ref",
                        columnNames = "transaction_ref"
                )
        }
)
public class Payment extends BaseModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flat_id", nullable = false)
    private Flat flat;

    private BigDecimal amountPaid;
    private LocalDateTime paymentDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMode paymentMode;

    @Column(name = "transaction_ref", length = 100)
    private String transactionRef;

    private String remarks;
    private String receivedBy;

    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean createdDuringReconciliation = false;

    @PrePersist
    public void prePersist() {
        if (paymentDate == null) {
            paymentDate = LocalDateTime.now();
        }
    }
}
