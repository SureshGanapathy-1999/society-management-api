package com.example.Society.Service;

import com.example.Society.DTO.AMCRequestDTO;
import com.example.Society.DTO.AMCResponseDTO;
import com.example.Society.Exception.ResourceNotFoundException;
import com.example.Society.Model.AMC;
import com.example.Society.Model.Society;
import com.example.Society.Repository.AMCRepository;
import com.example.Society.Repository.SocietyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class AMCService {

    private final AMCRepository amcRepository;
    private final SocietyRepository societyRepository;

    public AMCService(AMCRepository amcRepository, SocietyRepository societyRepository) {
        this.amcRepository = amcRepository;
        this.societyRepository = societyRepository;
    }

    @Transactional
    public AMCResponseDTO create(AMCRequestDTO request) {
        validateDates(request);
        Society society = societyRepository.findById(request.getSocietyId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Society not found with id: " + request.getSocietyId()));

        AMC amc = new AMC();
        amc.setSociety(society);
        apply(amc, request);
        if (request.getActive() != null) {
            amc.setActive(request.getActive());
        } else {
            amc.setActive(true);
        }
        return map(amcRepository.save(amc));
    }

    @Transactional(readOnly = true)
    public List<AMCResponseDTO> getAll(Long societyId, Boolean activeOnly) {
        List<AMC> records;
        if (societyId != null && Boolean.TRUE.equals(activeOnly)) {
            records = amcRepository.findBySocietyIdAndActiveTrueOrderByEndDateAsc(societyId);
        } else if (societyId != null) {
            records = amcRepository.findBySocietyIdOrderByEndDateAsc(societyId);
        } else if (Boolean.TRUE.equals(activeOnly)) {
            records = amcRepository.findAll().stream()
                    .filter(a -> Boolean.TRUE.equals(a.getActive()))
                    .toList();
        } else {
            records = amcRepository.findAll();
        }
        return records.stream().map(this::map).toList();
    }

    @Transactional(readOnly = true)
    public AMCResponseDTO getById(Long id) {
        return map(find(id));
    }

    @Transactional
    public AMCResponseDTO update(Long id, AMCRequestDTO request) {
        validateDates(request);
        AMC amc = find(id);
        if (!amc.getSociety().getId().equals(request.getSocietyId())) {
            Society society = societyRepository.findById(request.getSocietyId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Society not found with id: " + request.getSocietyId()));
            amc.setSociety(society);
        }
        apply(amc, request);
        if (request.getActive() != null) {
            amc.setActive(request.getActive());
        }
        return map(amcRepository.save(amc));
    }

    @Transactional
    public AMCResponseDTO changeActiveStatus(Long id, boolean active) {
        AMC amc = find(id);
        amc.setActive(active);
        return map(amcRepository.save(amc));
    }

    @Transactional
    public void delete(Long id) {
        amcRepository.delete(find(id));
    }

    @Transactional(readOnly = true)
    public List<AMCResponseDTO> expiringWithinDays(int days) {
        if (days < 0 || days > 365) {
            throw new IllegalArgumentException("Days must be between 0 and 365");
        }
        LocalDate today = LocalDate.now();
        return amcRepository.findByActiveTrueAndEndDateBetweenOrderByEndDateAsc(
                        today, today.plusDays(days))
                .stream().map(this::map).toList();
    }

    private AMC find(Long id) {
        return amcRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "AMC contract not found with id: " + id));
    }

    private void validateDates(AMCRequestDTO request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException(
                    "AMC end date cannot be before start date");
        }
        if (request.getAmount() <= 0) {
            throw new IllegalArgumentException("AMC amount must be greater than zero");
        }
    }

    private void apply(AMC amc, AMCRequestDTO request) {
        amc.setVendorName(request.getVendorName().trim());
        amc.setServiceName(request.getServiceName().trim());
        amc.setStartDate(request.getStartDate());
        amc.setEndDate(request.getEndDate());
        amc.setAmount(request.getAmount());
        amc.setPaymentFrequency(request.getPaymentFrequency());
        amc.setContactNumber(request.getContactNumber());
        amc.setNotes(request.getNotes());
    }

    private AMCResponseDTO map(AMC amc) {
        AMCResponseDTO dto = new AMCResponseDTO();
        dto.setId(amc.getId());
        dto.setSocietyId(amc.getSociety().getId());
        dto.setSocietyName(amc.getSociety().getSocietyName());
        dto.setVendorName(amc.getVendorName());
        dto.setServiceName(amc.getServiceName());
        dto.setStartDate(amc.getStartDate());
        dto.setEndDate(amc.getEndDate());
        dto.setAmount(amc.getAmount());
        dto.setPaymentFrequency(amc.getPaymentFrequency());
        dto.setContactNumber(amc.getContactNumber());
        dto.setNotes(amc.getNotes());
        dto.setActive(amc.getActive());
        dto.setCreatedAt(amc.getCreatedAt());
        return dto;
    }
}
