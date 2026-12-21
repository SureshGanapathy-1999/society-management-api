package com.example.Society.Model;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter

@Entity
@Table(
        name = "maintenance_late_fee",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_maintenance_penalty_date",
                        columnNames = {"maintenance_id","penalty_date"}
                )
        }
)

public class MaintenanceLateFee extends BaseModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maintenance_id", nullable = false)
    private Maintenance maintenance;

    @Column(name = "penalty_date", nullable = false)
    private LocalDate penaltyDate;

    @Column(name = "opening_balance", nullable = false , precision = 12, scale = 2)
    private BigDecimal openingBalance;

    @Column(name = "penalty_rate", nullable = false , precision = 5, scale = 4)
    private BigDecimal penaltyRate;

    @Column(name = "penalty_amount", nullable = false , precision = 12, scale = 2)
    private BigDecimal penaltyAmount;

    @Column(name = "closing_balance", nullable = false, precision = 12, scale = 2)
    private BigDecimal closingBalance;

}
