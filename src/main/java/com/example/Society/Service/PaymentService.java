package com.example.Society.Service;

import com.example.Society.Config.MaintenanceApprovalStatus;
import com.example.Society.Config.MaintenanceStatus;
import com.example.Society.Config.PaymentMode;
import com.example.Society.Config.PaymentStatus;
import com.example.Society.DTO.PaymentAllocationResponseDTO;
import com.example.Society.DTO.PaymentRequestDTO;
import com.example.Society.DTO.PaymentResponseDTO;
import com.example.Society.Model.Maintenance;
import com.example.Society.Model.Payment;
import com.example.Society.Model.PaymentAllocation;
import com.example.Society.Repository.MaintenanceRepository;
import com.example.Society.Repository.PaymentAllocationRepository;
import com.example.Society.Repository.PaymentRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final MaintenanceRepository maintenanceRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final PaymentReceiptService paymentReceiptService;
    private final Clock clock;

    public PaymentService(
            PaymentRepository paymentRepository,
            MaintenanceRepository maintenanceRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            PaymentReceiptService paymentReceiptService,
            Clock clock) {

        this.paymentRepository = paymentRepository;
        this.maintenanceRepository = maintenanceRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.paymentReceiptService = paymentReceiptService;
        this.clock = clock;
    }

    @Transactional
    public PaymentResponseDTO recordOfflinePayment(
            PaymentRequestDTO paymentRequestDTO,
            String receivedBy) {

        if (paymentRequestDTO.getPaymentMode() != PaymentMode.CASH
                && paymentRequestDTO.getPaymentMode() != PaymentMode.BANK_TRANSFER) {
            throw new IllegalArgumentException(
                    "Only cash and Bank Transfer payments are supported");
        }

        if (paymentRequestDTO.getAmountPaid() == null
                || paymentRequestDTO.getAmountPaid().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Amount paid must be greater than zero");
        }

        if (paymentRequestDTO.getPaymentDate() == null) {
            throw new IllegalArgumentException("Payment date is required");
        }

        LocalDate today = LocalDate.now(clock);

        if (paymentRequestDTO.getPaymentDate().isAfter(today)) {
            throw new IllegalArgumentException(
                    "Payment date cannot be in future");
        }

        String transactionRef = paymentRequestDTO.getTransactionRef();

        if (transactionRef != null && !transactionRef.isBlank()) {
            transactionRef = transactionRef.trim();

            if (paymentRepository.existsByTransactionRefIgnoreCase(transactionRef)) {
                throw new IllegalArgumentException(
                        "This Transaction ref is already recorded");
            }
        }

        // Fetch published bills in FIFO order.
        List<Maintenance> maintenanceBills =
                maintenanceRepository
                        .findByFlatIdAndApprovalStatusOrderByBillYearAscBillMonthAsc(
                                paymentRequestDTO.getFlatId(),
                                MaintenanceApprovalStatus.PUBLISHED
                        );

        if (maintenanceBills.isEmpty()) {
            throw new IllegalArgumentException(
                    "No published maintenance bills found for this flat");
        }

        // Calculate the outstanding balance across all published bills.
        BigDecimal totalOutstanding = BigDecimal.ZERO;

        List<BigDecimal> outstandingBalances = new ArrayList<>();

        for (Maintenance maintenance : maintenanceBills) {

            BigDecimal totalPaid =
                    paymentAllocationRepository
                            .sumAllocatedAmountByMaintenanceIdAndPaymentStatus(
                                    maintenance.getId(),
                                    PaymentStatus.SUCCESS
                            );

            if (totalPaid == null) {
                totalPaid = BigDecimal.ZERO;
            }

            BigDecimal outstanding =
                    maintenance.getTotalAmount().subtract(totalPaid);

            if (outstanding.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalStateException(
                        "Invalid outstanding balance for bill: "
                                + maintenance.getBillNumber());
            }

            outstandingBalances.add(outstanding);
            totalOutstanding = totalOutstanding.add(outstanding);
        }

        if (totalOutstanding.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "This flat has no outstanding maintenance dues");
        }

        if (paymentRequestDTO.getAmountPaid().compareTo(totalOutstanding) > 0) {
            throw new IllegalArgumentException(
                    "Payment amount cannot exceed total outstanding balance");
        }

        // Create one payment record for the actual collection.
        Payment payment = new Payment();

        payment.setFlat(maintenanceBills.get(0).getFlat());
        payment.setPaymentDate(
                paymentRequestDTO.getPaymentDate().atStartOfDay());
        payment.setAmountPaid(paymentRequestDTO.getAmountPaid());
        payment.setPaymentMode(paymentRequestDTO.getPaymentMode());
        payment.setPaymentStatus(PaymentStatus.SUCCESS);
        payment.setTransactionRef(transactionRef);
        payment.setRemarks(paymentRequestDTO.getRemarks());
        payment.setReceivedBy(receivedBy);

        Payment savedPayment = paymentRepository.save(payment);

        // Allocate the payment to the oldest outstanding bills first.
        BigDecimal remainingAmount = paymentRequestDTO.getAmountPaid();

        List<PaymentAllocationResponseDTO> allocationResponses =
                new ArrayList<>();

        for (int i = 0; i < maintenanceBills.size(); i++) {

            if (remainingAmount.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            Maintenance maintenance = maintenanceBills.get(i);
            BigDecimal outstanding = outstandingBalances.get(i);

            if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal allocationAmount =
                    remainingAmount.min(outstanding);

            PaymentAllocation paymentAllocation =
                    new PaymentAllocation();

            paymentAllocation.setPayment(savedPayment);
            paymentAllocation.setMaintenance(maintenance);
            paymentAllocation.setAmountAllocated(allocationAmount);

            PaymentAllocation savedAllocation =
                    paymentAllocationRepository.save(paymentAllocation);

            // Issue a receipt for every bill this payment is allocated to.
            paymentReceiptService.createForAllocation(savedAllocation);

            remainingAmount = remainingAmount.subtract(allocationAmount);

            BigDecimal previousTotalPaid =
                    maintenance.getTotalAmount().subtract(outstanding);

            BigDecimal finalTotalPaid =
                    previousTotalPaid.add(allocationAmount);

            if (finalTotalPaid.compareTo(maintenance.getTotalAmount()) >= 0) {
                maintenance.setMaintenanceStatus(MaintenanceStatus.PAID);
            } else if (maintenance.getDueDate().isBefore(today)) {
                maintenance.setMaintenanceStatus(MaintenanceStatus.OVERDUE);
            } else {
                maintenance.setMaintenanceStatus(MaintenanceStatus.PENDING);
            }

            maintenanceRepository.save(maintenance);

            // Prepare allocation response.
            PaymentAllocationResponseDTO allocationResponse =
                    new PaymentAllocationResponseDTO();

            allocationResponse.setMaintenanceId(maintenance.getId());
            allocationResponse.setBillNumber(maintenance.getBillNumber());
            allocationResponse.setBillMonth(maintenance.getBillMonth());
            allocationResponse.setBillYear(maintenance.getBillYear());
            allocationResponse.setAmountAllocated(allocationAmount);

            allocationResponses.add(allocationResponse);
        }

        if (remainingAmount.compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalStateException(
                    "Payment allocation was incomplete");
        }

        // Prepare payment response.
        PaymentResponseDTO response = new PaymentResponseDTO();

        response.setId(savedPayment.getId());
        response.setFlatId(savedPayment.getFlat().getId());
        response.setAmountPaid(savedPayment.getAmountPaid());
        response.setPaymentDate(savedPayment.getPaymentDate());
        response.setPaymentStatus(savedPayment.getPaymentStatus());
        response.setPaymentMode(savedPayment.getPaymentMode());
        response.setTransactionRef(savedPayment.getTransactionRef());
        response.setRemarks(savedPayment.getRemarks());
        response.setReceivedBy(savedPayment.getReceivedBy());
        response.setCreatedAt(savedPayment.getCreatedAt());
        response.setAllocations(allocationResponses);

        return response;
    }

    @Transactional
    public List<PaymentResponseDTO> getAllPayments() {
        return paymentRepository.findAllNewestFirst().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public List<PaymentResponseDTO> getPaymentsByFlat(Long flatId) {
        return paymentRepository.findByFlatIdNewestFirst(flatId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public List<PaymentResponseDTO> getMyPayments(String username) {
        return paymentRepository.findByOwnerUsernameNewestFirst(username).stream()
                .map(this::toResponse)
                .toList();
    }

    private PaymentResponseDTO toResponse(Payment payment) {
        List<PaymentAllocationResponseDTO> allocations = new ArrayList<>();
        for (PaymentAllocation allocation :
                paymentAllocationRepository.findByPaymentId(payment.getId())) {
            Maintenance maintenance = allocation.getMaintenance();
            PaymentAllocationResponseDTO dto = new PaymentAllocationResponseDTO();
            dto.setMaintenanceId(maintenance.getId());
            dto.setBillNumber(maintenance.getBillNumber());
            dto.setBillMonth(maintenance.getBillMonth());
            dto.setBillYear(maintenance.getBillYear());
            dto.setAmountAllocated(allocation.getAmountAllocated());
            allocations.add(dto);
        }

        PaymentResponseDTO response = new PaymentResponseDTO();
        response.setId(payment.getId());
        response.setFlatId(payment.getFlat().getId());
        response.setAmountPaid(payment.getAmountPaid());
        response.setPaymentDate(payment.getPaymentDate());
        response.setPaymentStatus(payment.getPaymentStatus());
        response.setPaymentMode(payment.getPaymentMode());
        response.setTransactionRef(payment.getTransactionRef());
        response.setRemarks(payment.getRemarks());
        response.setReceivedBy(payment.getReceivedBy());
        response.setCreatedAt(payment.getCreatedAt());
        response.setAllocations(allocations);
        return response;
    }

    @Transactional
    public PaymentResponseDTO recordReconciliationPayment(
            PaymentRequestDTO paymentRequestDTO,
            String receivedBy) {

        if (paymentRequestDTO.getPaymentMode() != PaymentMode.BANK_TRANSFER) {
            throw new IllegalArgumentException(
                    "Reconciliation payments must use bank transfer");
        }

        // Reuse existing validation, payment creation and FIFO allocation.
        PaymentResponseDTO response =
                recordOfflinePayment(paymentRequestDTO, receivedBy);

        Payment payment = paymentRepository.findById(response.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Created reconciliation payment could not be found"));

        // Identify this payment as reconciliation-created.
        payment.setCreatedDuringReconciliation(true);

        paymentRepository.save(payment);

        return response;
    }

    @Transactional
    public void reverseReconciliationPayment(
            Long paymentId,
            String reason) {

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "Reversal reason is required");
        }

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found with id: " + paymentId));

        // Protect normal offline payments.
        if (!payment.isCreatedDuringReconciliation()) {
            throw new IllegalArgumentException(
                    "Only reconciliation-created payments can be reversed");
        }

        if (payment.getPaymentStatus() != PaymentStatus.SUCCESS) {
            throw new IllegalArgumentException(
                    "Only successful payments can be reversed");
        }

        // Retrieve existing allocations before cancelling the payment.
        List<PaymentAllocation> allocations =
                paymentAllocationRepository.findByPaymentId(paymentId);

        if (allocations.isEmpty()) {
            throw new IllegalStateException(
                    "No payment allocations found for this payment");
        }

        // Cancel payment without deleting its allocation records.
        payment.setPaymentStatus(PaymentStatus.CANCELLED);
        payment.setRemarks(
                (payment.getRemarks() == null ? "" : payment.getRemarks())
                        + " | Reversal reason: " + reason.trim());

        paymentRepository.saveAndFlush(payment);

        LocalDate today = LocalDate.now(clock);

        // Recalculate every affected maintenance bill.
        for (PaymentAllocation allocation : allocations) {

            Maintenance maintenance = allocation.getMaintenance();

            BigDecimal totalPaid =
                    paymentAllocationRepository
                            .sumAllocatedAmountByMaintenanceIdAndPaymentStatus(
                                    maintenance.getId(),
                                    PaymentStatus.SUCCESS);

            if (totalPaid == null) {
                totalPaid = BigDecimal.ZERO;
            }

            if (totalPaid.compareTo(maintenance.getTotalAmount()) >= 0) {

                maintenance.setMaintenanceStatus(MaintenanceStatus.PAID);

            } else if (maintenance.getDueDate().isBefore(today)) {

                maintenance.setMaintenanceStatus(MaintenanceStatus.OVERDUE);

            } else {

                maintenance.setMaintenanceStatus(MaintenanceStatus.PENDING);
            }

            maintenanceRepository.save(maintenance);
        }
    }
}
