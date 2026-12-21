package com.example.Society.Repository;


import com.example.Society.Model.MaintenanceLateFee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface MaintenanceLateFeeRepository extends JpaRepository<MaintenanceLateFee, Long> {

    boolean existsByMaintenanceIdAndPenaltyDate(Long maintenanceId, LocalDate penaltyDate);

    List<MaintenanceLateFee> findByMaintenanceIdOrderByPenaltyDateAsc(Long maintenanceId);

    void deleteByMaintenanceId(Long maintenanceId);
}
