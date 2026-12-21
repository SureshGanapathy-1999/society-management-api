package com.example.Society.Service;


import com.example.Society.Config.MaintenanceApprovalStatus;
import com.example.Society.Config.MaintenanceStatus;
import com.example.Society.Config.PaymentStatus;
import com.example.Society.DTO.MaintenanceBulkRequestDTO;
import com.example.Society.DTO.MaintenanceRequestDTO;
import com.example.Society.DTO.MaintenanceResponseDTO;
import com.example.Society.Exception.DuplicateMaintenanceBillException;
import com.example.Society.Exception.ResourceNotFoundException;
import com.example.Society.Model.Flat;
import com.example.Society.Model.Maintenance;
import com.example.Society.Model.MaintenanceLateFee;
import com.example.Society.Model.PaymentAllocation;
import com.example.Society.Repository.FlatRepository;
import com.example.Society.Repository.MaintenanceLateFeeRepository;
import com.example.Society.Repository.MaintenanceRepository;

import com.example.Society.Repository.PaymentAllocationRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class MaintenanceService {

    private final MaintenanceRepository maintenanceRepository;
    private final FlatRepository flatRepository;
    private final MaintenanceLateFeeRepository maintenanceLateFeeRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final Clock clock;

    public MaintenanceService(MaintenanceRepository maintenanceRepository,
                              FlatRepository flatRepository ,
                              MaintenanceLateFeeRepository maintenanceLateFeeRepository ,
                              PaymentAllocationRepository paymentAllocationRepository,
                              Clock clock) {
        this.maintenanceRepository = maintenanceRepository;
        this.flatRepository = flatRepository;
        this.maintenanceLateFeeRepository = maintenanceLateFeeRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.clock = clock;
    }

    public List<MaintenanceResponseDTO> getAllMaintenanceBills() {

        List<Maintenance> maintenanceList =  maintenanceRepository.findAll();

        return maintenanceList.stream()
                .map(this::convertDTO)
                .toList();
    }

    @Transactional
    public MaintenanceResponseDTO createMaintenanceBill(MaintenanceRequestDTO maintenanceRequestDTO) {

        Flat flat = flatRepository.findById(maintenanceRequestDTO.getFlatId())
                .orElseThrow(() -> new ResourceNotFoundException("Flat not found with id: " + maintenanceRequestDTO.getFlatId()));

        boolean billExists = maintenanceRepository.existsByFlatIdAndBillMonthAndBillYear(
                maintenanceRequestDTO.getFlatId(),
                maintenanceRequestDTO.getBillMonth(),
                maintenanceRequestDTO.getBillYear()
        );

        if(billExists){
            throw new DuplicateMaintenanceBillException("Maintenance bill already exists for this flat and billing period");
        }

        BigDecimal ratePerSqft = new BigDecimal("3");

        BigDecimal maintenanceCost  = flat.getFlatSqft().multiply(ratePerSqft);

        Maintenance maintenance = new Maintenance();

        maintenance.setFlat(flat);
        maintenance.setBillMonth(maintenanceRequestDTO.getBillMonth());
        maintenance.setBillYear(maintenanceRequestDTO.getBillYear());
        maintenance.setMaintenanceCost(maintenanceCost);
        maintenance.setLateFee(BigDecimal.ZERO);
        maintenance.setTotalAmount(maintenanceCost);
        maintenance.setDueDate(LocalDate.of(maintenanceRequestDTO.getBillYear(),
                        maintenanceRequestDTO.getBillMonth(),
                        15));
        maintenance.setMaintenanceStatus(MaintenanceStatus.PENDING);
        maintenance.setGeneratedAt(LocalDateTime.now());
        maintenance.setApprovalStatus(MaintenanceApprovalStatus.DRAFT);
        maintenance.setGeneratedBy(SecurityContextHolder.getContext().getAuthentication().getName());
        maintenance.setBillNumber(
                "MB-" + UUID.randomUUID().toString().substring(0,8));

        Maintenance savedMaintenance = maintenanceRepository.save(maintenance);

        return convertDTO(savedMaintenance);
    }

    @Transactional
    public List<MaintenanceResponseDTO> generateMaintenanceBillsForAllFlats(MaintenanceBulkRequestDTO maintenanceRequestDTO) {

        List<Flat> flats = flatRepository.findAll();
        List<MaintenanceResponseDTO> generatedBills = new ArrayList<>();

        for (Flat flat : flats) {

            boolean billExists = maintenanceRepository.existsByFlatIdAndBillMonthAndBillYear(
                    flat.getId(),
                    maintenanceRequestDTO.getBillMonth(),
                    maintenanceRequestDTO.getBillYear()
            );

            if(billExists){
                continue;
            }

            BigDecimal ratePerSqft = new BigDecimal("3");
            BigDecimal maintenanceCost  = flat.getFlatSqft().multiply(ratePerSqft);

            Maintenance maintenance = new Maintenance();
            maintenance.setFlat(flat);
            maintenance.setBillMonth(maintenanceRequestDTO.getBillMonth());
            maintenance.setBillYear(maintenanceRequestDTO.getBillYear());
            maintenance.setMaintenanceCost(maintenanceCost);
            maintenance.setLateFee(BigDecimal.ZERO);
            maintenance.setTotalAmount(maintenanceCost);
            maintenance.setDueDate(LocalDate.of(maintenanceRequestDTO.getBillYear(),
                    maintenanceRequestDTO.getBillMonth(),
                    15));
            maintenance.setMaintenanceStatus(MaintenanceStatus.GENERATED);
            maintenance.setGeneratedAt(LocalDateTime.now());
            maintenance.setApprovalStatus(MaintenanceApprovalStatus.DRAFT);
            maintenance.setGeneratedBy(SecurityContextHolder.getContext().getAuthentication().getName());
            maintenance.setBillNumber(
                    "MB-" + UUID.randomUUID().toString().substring(0,8)
            );
            Maintenance savedMaintenance = maintenanceRepository.save(maintenance);
            generatedBills.add(convertDTO(savedMaintenance));
        }

        return generatedBills;
    }

    @Transactional
    public List<MaintenanceResponseDTO> submitBillsForApproval(
            Integer billMonth,
            Integer billYear,
            String username) {

        List<Maintenance> bills = maintenanceRepository.findByBillMonthAndBillYearAndApprovalStatusIn(
                billMonth, billYear, List.of(MaintenanceApprovalStatus.DRAFT, MaintenanceApprovalStatus.REJECTED));

        if (bills.isEmpty()) {
            throw new ResourceNotFoundException("No draft maintenance bills found for the selected month");
        }

        for (Maintenance maintenance : bills) {
            maintenance.setApprovalStatus(MaintenanceApprovalStatus.PENDING_APPROVAL);
            maintenance.setSubmittedBy(username);
            maintenance.setSubmittedAt(LocalDateTime.now());
        }

        List<Maintenance> savedBills = maintenanceRepository.saveAll(bills);

        return savedBills.stream().map(this::convertDTO).toList();

    }

    @Transactional
    public MaintenanceResponseDTO approveMaintenanceBill(Long billId, String username) {

        Maintenance maintenance = maintenanceRepository.findById(billId)
                .orElseThrow( () -> new ResourceNotFoundException("No maintenance bill found with id: " + billId) );

        if( maintenance.getApprovalStatus() !=  MaintenanceApprovalStatus.PENDING_APPROVAL){
            throw new IllegalStateException("Only bills pending approval can be approved");
        }

        if(username.equals(maintenance.getGeneratedBy()) || username.equals(maintenance.getSubmittedBy())){
            throw new IllegalStateException("The bill generator or submitter cannot approve this bill");
        }

        maintenance.setApprovalStatus(MaintenanceApprovalStatus.APPROVED);
        maintenance.setApprovedBy(username);
        maintenance.setApprovedAt(LocalDateTime.now());
        maintenance.setRejectionReason(null);

        Maintenance savedMaintenance = maintenanceRepository.save(maintenance);

        return convertDTO(savedMaintenance);
    }

    @Transactional
    public MaintenanceResponseDTO rejectMaintenanceBill(Long billId, String username , String rejectionReason) {

        Maintenance maintenance = maintenanceRepository.findById(billId)
                .orElseThrow(  () -> new ResourceNotFoundException("No maintenance bill found with id: " + billId));

        if(maintenance.getApprovalStatus() != MaintenanceApprovalStatus.PENDING_APPROVAL){
            throw new IllegalStateException("Only bills pending approval can be rejected");
        }

        if(rejectionReason == null || rejectionReason.isBlank()){
            throw new IllegalStateException("The rejection reason can't be empty");
        }

        maintenance.setApprovalStatus(MaintenanceApprovalStatus.REJECTED);
        maintenance.setRejectionReason(rejectionReason.trim());
        maintenance.setRejectedBy(username);
        maintenance.setRejectedAt(LocalDateTime.now());

        Maintenance savedMaintenance = maintenanceRepository.save(maintenance);

        return convertDTO(savedMaintenance);
    }

    @Transactional
    public MaintenanceResponseDTO recalculateRejectedBill(Long billId){

        Maintenance maintenance = maintenanceRepository.findById(billId)
                .orElseThrow( () -> new ResourceNotFoundException("No maintenance found with id: " + billId));

        if(maintenance.getApprovalStatus() != MaintenanceApprovalStatus.REJECTED){
            throw new IllegalStateException("Only rejected bills can be recalculated");
        }

        BigDecimal ratePerSqft = new BigDecimal("3");

        BigDecimal updatedMaintenanceCost = maintenance.getFlat().getFlatSqft().multiply(ratePerSqft);

        maintenance.setMaintenanceCost(updatedMaintenanceCost);

        maintenance.setTotalAmount(updatedMaintenanceCost.add(maintenance.getLateFee()));

        Maintenance savedMaintenance = maintenanceRepository.save(maintenance);

        return convertDTO(savedMaintenance);
    }

    @Transactional
    public MaintenanceResponseDTO publishMaintenanceBill(Long billId, String username) {

        Maintenance maintenance = maintenanceRepository.findById(billId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No maintenance bill found with id: " + billId));

        if (maintenance.getApprovalStatus() != MaintenanceApprovalStatus.APPROVED) {
            throw new IllegalStateException("Only approved bills can be published");
        }

        maintenance.setApprovalStatus(MaintenanceApprovalStatus.PUBLISHED);
        maintenance.setPublishedBy(username);
        maintenance.setPublishedAt(LocalDateTime.now(clock));

        Maintenance savedMaintenance = maintenanceRepository.save(maintenance);

        return convertDTO(savedMaintenance);
    }

    @Transactional(readOnly = true)
    public List<MaintenanceResponseDTO> getMyMaintenanceBills(String username){
        return maintenanceRepository.findByFlat_Owner_User_UsernameOrderByBillYearDescBillMonthDesc(username)
                .stream().map(this::convertDTO).toList();
    }

    @Transactional
    public int calculateLateFee() {
        LocalDate today = LocalDate.now(clock);

        BigDecimal penaltyRate = new BigDecimal("0.0175");

        List<Maintenance> publishedBills = maintenanceRepository.findByApprovalStatus(
                MaintenanceApprovalStatus.PUBLISHED
        );

        int updatedCount = 0;

        for (Maintenance maintenance : publishedBills) {

            if(maintenance.getPublishedAt() == null){
                continue;
            }

            LocalDate firstPenaltyDate = YearMonth.from(maintenance.getPublishedAt()
                    .toLocalDate()).plusMonths(1).atDay(1);

            if(today.isBefore(firstPenaltyDate)){
                continue;
            }

            List<PaymentAllocation> allocations =
                    paymentAllocationRepository.
                            findByMaintenanceIdAndPaymentPaymentStatusOrderByPaymentPaymentDateAsc(
                            maintenance.getId(),
                            PaymentStatus.SUCCESS
                    );

            BigDecimal balance = maintenance.getMaintenanceCost().setScale(2, RoundingMode.HALF_UP);

            BigDecimal totalLateFee = BigDecimal.ZERO;

            List<MaintenanceLateFee> feeRecords = new ArrayList<>();

            int paymentIndex = 0;

            LocalDate penaltyDate = firstPenaltyDate;

            while(!penaltyDate.isAfter(today)){

                while (paymentIndex < allocations.size()){

                    PaymentAllocation allocation = allocations.get(paymentIndex);

                    LocalDate paymentDate = allocation.getPayment().getPaymentDate().toLocalDate();

                    if(!paymentDate.isBefore(penaltyDate)){
                        break;
                    }

                    balance = applyAllocation(balance , allocation);
                    paymentIndex++;
                }

                // Apply the monthly penalty before payments on this date.
                if (balance.compareTo(BigDecimal.ZERO) > 0) {

                    BigDecimal openingBalance = balance;

                    BigDecimal penaltyAmount = openingBalance
                            .multiply(penaltyRate)
                            .setScale(2, RoundingMode.HALF_UP);

                    balance = openingBalance.add(penaltyAmount);

                    totalLateFee = totalLateFee.add(penaltyAmount);

                    MaintenanceLateFee feeRecord = new MaintenanceLateFee();

                    feeRecord.setMaintenance(maintenance);
                    feeRecord.setPenaltyDate(penaltyDate);
                    feeRecord.setOpeningBalance(openingBalance);
                    feeRecord.setPenaltyRate(penaltyRate);
                    feeRecord.setPenaltyAmount(penaltyAmount);
                    feeRecord.setClosingBalance(balance);

                    feeRecords.add(feeRecord);
                }

                // Apply payments made on the penalty date after the fee.
                while (paymentIndex < allocations.size()) {

                    PaymentAllocation allocation = allocations.get(paymentIndex);

                    LocalDate paymentDate =
                            allocation.getPayment().getPaymentDate().toLocalDate();

                    if (!paymentDate.isEqual(penaltyDate)) {
                        break;
                    }

                    balance = applyAllocation(balance, allocation);
                    paymentIndex++;
                }

                penaltyDate = penaltyDate.plusMonths(1);
            }

            // Apply remaining payments made after the last penalty date.
            while (paymentIndex < allocations.size()) {

                PaymentAllocation allocation = allocations.get(paymentIndex);

                LocalDate paymentDate =
                        allocation.getPayment().getPaymentDate().toLocalDate();

                if (paymentDate.isAfter(today)) {
                    break;
                }

                balance = applyAllocation(balance, allocation);
                paymentIndex++;
            }

            BigDecimal previousLateFee = maintenance.getLateFee();
            MaintenanceStatus previousStatus = maintenance.getMaintenanceStatus();

            // Rebuild the fee history.
            maintenanceLateFeeRepository.deleteByMaintenanceId(maintenance.getId());
            maintenanceLateFeeRepository.flush();

            maintenanceLateFeeRepository.saveAll(feeRecords);

            maintenance.setLateFee(totalLateFee);
            maintenance.setTotalAmount(
                    maintenance.getMaintenanceCost().add(totalLateFee)
            );

            if (balance.compareTo(BigDecimal.ZERO) <= 0) {
                maintenance.setMaintenanceStatus(MaintenanceStatus.PAID);
            } else if (!today.isBefore(firstPenaltyDate)) {
                maintenance.setMaintenanceStatus(MaintenanceStatus.OVERDUE);
            } else {
                maintenance.setMaintenanceStatus(MaintenanceStatus.PENDING);
            }

            maintenanceRepository.save(maintenance);

            if (previousLateFee.compareTo(totalLateFee) != 0
                    || previousStatus != maintenance.getMaintenanceStatus()) {
                updatedCount++;
            }
        }

        return updatedCount;
    }

    private BigDecimal applyAllocation(BigDecimal balance, PaymentAllocation allocation) {

        BigDecimal amount = allocation.getAmountAllocated();

        if(amount == null || amount.compareTo(BigDecimal.ZERO) <= 0){
            throw new IllegalStateException("Invalid payment allocation for allocation ID: " + allocation.getId());
        }

        if(amount.compareTo(balance) > 0){
            throw new IllegalStateException("Payment allocation exceeds outstanding balance for maintenance ID"
                    + allocation.getMaintenance().getId());
        }

        return balance.subtract(amount).setScale(2, RoundingMode.HALF_UP);
    }

    private MaintenanceResponseDTO convertDTO(Maintenance maintenance) {

        MaintenanceResponseDTO dto = new MaintenanceResponseDTO();

        dto.setId(maintenance.getId());
        dto.setBillNumber(maintenance.getBillNumber());
        dto.setFlatId(maintenance.getFlat().getId());
        dto.setBillMonth(maintenance.getBillMonth());
        dto.setBillYear(maintenance.getBillYear());
        dto.setMaintenanceCost(maintenance.getMaintenanceCost());
        dto.setLateFee(maintenance.getLateFee());
        dto.setTotalAmount(maintenance.getTotalAmount());
        dto.setDueDate(maintenance.getDueDate());
        dto.setMaintenanceStatus(maintenance.getMaintenanceStatus());
        dto.setGeneratedAt(maintenance.getGeneratedAt());
        dto.setApprovalStatus(maintenance.getApprovalStatus());

        dto.setGeneratedBy(maintenance.getGeneratedBy());
        dto.setSubmittedBy(maintenance.getSubmittedBy());
        dto.setApprovedBy(maintenance.getApprovedBy());
        dto.setRejectedBy(maintenance.getRejectedBy());
        dto.setPublishedBy(maintenance.getPublishedBy());

        dto.setSubmittedAt(maintenance.getSubmittedAt());
        dto.setApprovedAt(maintenance.getApprovedAt());
        dto.setRejectedAt(maintenance.getRejectedAt());
        dto.setPublishedAt(maintenance.getPublishedAt());

        dto.setRejectionReason(maintenance.getRejectionReason());

        return dto;
    }
}
