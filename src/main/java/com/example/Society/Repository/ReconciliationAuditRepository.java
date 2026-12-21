package com.example.Society.Repository;

import com.example.Society.Model.ReconciliationAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconciliationAuditRepository
        extends JpaRepository<ReconciliationAudit, Long> {

    List<ReconciliationAudit> findByReconciliationRowIdOrderByPerformedAtAsc(Long rowId);
}
