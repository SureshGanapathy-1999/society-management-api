package com.example.Society.Repository;

import com.example.Society.Model.ReconciliationBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconciliationBatchRepository
        extends JpaRepository<ReconciliationBatch, Long> {

    List<ReconciliationBatch> findBySocietyIdOrderByImportedAtDesc(Long societyId);
}
