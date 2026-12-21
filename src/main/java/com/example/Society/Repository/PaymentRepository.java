package com.example.Society.Repository;

import com.example.Society.Model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    boolean existsByTransactionRef(String transactionRef);

    boolean existsByTransactionRefIgnoreCase(String transactionRef);

    Optional<Payment> findByTransactionRefIgnoreCase(String transactionRef);

    @Query("select p from Payment p order by p.paymentDate desc, p.id desc")
    List<Payment> findAllNewestFirst();

    @Query("select p from Payment p where p.flat.id = :flatId order by p.paymentDate desc, p.id desc")
    List<Payment> findByFlatIdNewestFirst(@Param("flatId") Long flatId);

    @Query("select p from Payment p where p.flat.owner.user.username = :username order by p.paymentDate desc, p.id desc")
    List<Payment> findByOwnerUsernameNewestFirst(@Param("username") String username);
}
