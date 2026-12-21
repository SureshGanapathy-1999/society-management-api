package com.example.Society.Repository;

import com.example.Society.Config.ExpenseApprovalStatus;
import com.example.Society.Model.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findBySocietyIdOrderByExpenseDateDesc(Long societyId);

    List<Expense> findBySocietyIdAndApprovalStatusOrderByExpenseDateDesc(
            Long societyId, ExpenseApprovalStatus approvalStatus);
}
