package com.example.Society.Repository;

import com.example.Society.Model.ReconciliationRow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconciliationRowRepository
        extends JpaRepository<ReconciliationRow, Long> {

    List<ReconciliationRow> findByBatchIdOrderByRowNumberAsc(Long batchId);
}
