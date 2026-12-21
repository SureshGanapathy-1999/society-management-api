package com.example.Society.Repository;

import com.example.Society.Model.AMC;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface AMCRepository extends JpaRepository<AMC, Long> {

    List<AMC> findBySocietyIdOrderByEndDateAsc(Long societyId);

    List<AMC> findBySocietyIdAndActiveTrueOrderByEndDateAsc(Long societyId);

    List<AMC> findByActiveTrueAndEndDateBetweenOrderByEndDateAsc(
            LocalDate from, LocalDate to);
}
