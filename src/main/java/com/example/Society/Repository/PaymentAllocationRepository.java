package com.example.Society.Repository;

import com.example.Society.Config.PaymentStatus;
import com.example.Society.Model.PaymentAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, Long> {

    @Query("""
        SELECT SUM(pa.amountAllocated)
        FROM PaymentAllocation pa
        WHERE pa.maintenance.id = :maintenanceId
        AND pa.payment.paymentStatus = :paymentStatus
        """)
    BigDecimal sumAllocatedAmountByMaintenanceIdAndPaymentStatus(
            @Param("maintenanceId") Long maintenanceId,
            @Param("paymentStatus") PaymentStatus paymentStatus
    );

    @Query("""
        SELECT SUM(pa.amountAllocated)
        FROM PaymentAllocation pa
        WHERE pa.maintenance.id = :maintenanceId
        AND pa.payment.paymentStatus = :paymentStatus
        AND pa.payment.paymentDate < :cutoffDateTime
        """)
    BigDecimal sumAllocatedAmountBeforeDate(
            @Param("maintenanceId") Long maintenanceId,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            @Param("cutoffDateTime") LocalDateTime cutoffDateTime
    );

    List<PaymentAllocation> findByMaintenanceIdAndPaymentPaymentStatusOrderByPaymentPaymentDateAsc(
            Long maintenanceId,
            PaymentStatus paymentStatus
    );

    List<PaymentAllocation> findByPaymentId(Long paymentId);
}
