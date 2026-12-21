package com.example.Society.Service;

import com.example.Society.DTO.PaymentReceiptResponseDTO;
import com.example.Society.Exception.ResourceNotFoundException;
import com.example.Society.Model.PaymentAllocation;
import com.example.Society.Model.PaymentReceipt;
import com.example.Society.Repository.PaymentReceiptRepository;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentReceiptService {

    private final PaymentReceiptRepository receiptRepository;

    public PaymentReceiptService(PaymentReceiptRepository receiptRepository) {
        this.receiptRepository = receiptRepository;
    }

    @Transactional
    public PaymentReceiptResponseDTO createForAllocation(PaymentAllocation allocation) {
        if (receiptRepository.existsByPaymentAllocationId(allocation.getId())) {
            return map(receiptRepository.findByPaymentAllocationPaymentIdOrderByIssuedAtAsc(
                    allocation.getPayment().getId()).stream()
                    .filter(r -> r.getPaymentAllocation().getId().equals(allocation.getId()))
                    .findFirst()
                    .orElseThrow());
        }

        PaymentReceipt receipt = new PaymentReceipt();
        receipt.setPaymentAllocation(allocation);
        receipt.setAmount(allocation.getAmountAllocated());
        receipt.setIssuedAt(allocation.getPayment().getPaymentDate());

        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        receipt.setReceiptNumber("RCT-" + datePart + "-" + suffix);

        return map(receiptRepository.save(receipt));
    }

    @Transactional(readOnly = true)
    public List<PaymentReceiptResponseDTO> getAll() {
        return receiptRepository.findAllNewestFirst().stream().map(this::map).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentReceiptResponseDTO> getMyReceipts(String username) {
        return receiptRepository.findByOwnerUsernameNewestFirst(username).stream()
                .map(this::map).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentReceiptResponseDTO> getByPaymentId(
            Long paymentId, String username, boolean privileged) {
        List<PaymentReceipt> receipts =
                receiptRepository.findByPaymentAllocationPaymentIdOrderByIssuedAtAsc(paymentId);
        receipts.forEach(receipt -> verifyAccess(receipt, username, privileged));
        return receipts.stream().map(this::map).toList();
    }

    @Transactional(readOnly = true)
    public PaymentReceiptResponseDTO getById(
            Long receiptId, String username, boolean privileged) {
        PaymentReceipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Receipt not found with id: " + receiptId));
        verifyAccess(receipt, username, privileged);
        return map(receipt);
    }

    private void verifyAccess(PaymentReceipt receipt, String username, boolean privileged) {
        if (privileged) {
            return;
        }
        var owner = receipt.getPaymentAllocation().getPayment().getFlat().getOwner();
        if (owner == null || owner.getUser() == null
                || !username.equals(owner.getUser().getUsername())) {
            throw new AccessDeniedException("You cannot access this receipt");
        }
    }

    private PaymentReceiptResponseDTO map(PaymentReceipt receipt) {
        PaymentAllocation allocation = receipt.getPaymentAllocation();
        var payment = allocation.getPayment();
        var maintenance = allocation.getMaintenance();
        var flat = payment.getFlat();

        PaymentReceiptResponseDTO dto = new PaymentReceiptResponseDTO();
        dto.setId(receipt.getId());
        dto.setReceiptNumber(receipt.getReceiptNumber());
        dto.setPaymentId(payment.getId());
        dto.setAllocationId(allocation.getId());
        dto.setFlatId(flat.getId());
        dto.setFlatNumber(flat.getFlatNumber());
        dto.setSocietyName(flat.getWing().getSociety().getSocietyName());
        dto.setWingName(flat.getWing().getWingName());
        dto.setBillNumber(maintenance.getBillNumber());
        dto.setBillMonth(maintenance.getBillMonth());
        dto.setBillYear(maintenance.getBillYear());
        dto.setAmount(receipt.getAmount());
        dto.setPaymentDate(payment.getPaymentDate());
        dto.setIssuedAt(receipt.getIssuedAt());
        dto.setPaymentMode(payment.getPaymentMode().name());
        dto.setTransactionReference(payment.getTransactionRef());
        return dto;
    }
}
