package com.example.Society.Repository;

import com.example.Society.Model.PaymentReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentReceiptRepository extends JpaRepository<PaymentReceipt, Long> {

    boolean existsByPaymentAllocationId(Long allocationId);

    List<PaymentReceipt> findByPaymentAllocationPaymentIdOrderByIssuedAtAsc(Long paymentId);

    Optional<PaymentReceipt> findByReceiptNumber(String receiptNumber);

    @Query("select r from PaymentReceipt r order by r.issuedAt desc, r.id desc")
    List<PaymentReceipt> findAllNewestFirst();

    @Query("select r from PaymentReceipt r where r.paymentAllocation.payment.flat.owner.user.username = :username order by r.issuedAt desc, r.id desc")
    List<PaymentReceipt> findByOwnerUsernameNewestFirst(@Param("username") String username);
}
