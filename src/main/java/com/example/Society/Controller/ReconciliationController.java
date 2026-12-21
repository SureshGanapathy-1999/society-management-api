package com.example.Society.Controller;

import com.example.Society.DTO.ReconciliationActionRequestDTO;
import com.example.Society.DTO.ReconciliationAuditResponseDTO;
import com.example.Society.DTO.ReconciliationBatchResponseDTO;
import com.example.Society.DTO.ReconciliationCreatePaymentRequestDTO;
import com.example.Society.DTO.ReconciliationRowResponseDTO;
import com.example.Society.Service.ReconciliationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/reconciliation")
@PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public ReconciliationBatchResponseDTO importStatement(
            @RequestParam("file") MultipartFile file,
            @RequestParam("societyId") Long societyId,
            Authentication authentication) {
        return reconciliationService.importStatement(
                file, societyId, authentication.getName());
    }

    @GetMapping("/batches")
    public List<ReconciliationBatchResponseDTO> getBatches(
            @RequestParam Long societyId) {
        return reconciliationService.getBatches(societyId);
    }

    @GetMapping("/batches/{batchId}")
    public ReconciliationBatchResponseDTO getBatch(@PathVariable Long batchId) {
        return reconciliationService.getBatch(batchId);
    }

    @GetMapping("/rows/{rowId}/audit")
    public List<ReconciliationAuditResponseDTO> getAuditHistory(
            @PathVariable Long rowId) {
        return reconciliationService.getAuditHistory(rowId);
    }

    @PostMapping("/rows/{rowId}/match/{paymentId}")
    public ReconciliationRowResponseDTO manuallyMatch(
            @PathVariable Long rowId,
            @PathVariable Long paymentId,
            @Valid @RequestBody ReconciliationActionRequestDTO request,
            Authentication authentication) {
        return reconciliationService.manuallyMatch(
                rowId, paymentId, request.getReason(), authentication.getName());
    }

    @PostMapping("/rows/{rowId}/accept-difference")
    public ReconciliationRowResponseDTO acceptDifference(
            @PathVariable Long rowId,
            @Valid @RequestBody ReconciliationActionRequestDTO request,
            Authentication authentication) {
        return reconciliationService.acceptDifference(
                rowId, request.getReason(), authentication.getName());
    }

    @PostMapping("/rows/{rowId}/create-payment")
    public ReconciliationRowResponseDTO createPayment(
            @PathVariable Long rowId,
            @Valid @RequestBody ReconciliationCreatePaymentRequestDTO request,
            Authentication authentication) {
        return reconciliationService.createPaymentForUnmatchedRow(
                rowId, request, authentication.getName());
    }

    @PostMapping("/rows/{rowId}/ignore")
    public ReconciliationRowResponseDTO ignoreRow(
            @PathVariable Long rowId,
            @Valid @RequestBody ReconciliationActionRequestDTO request,
            Authentication authentication) {
        return reconciliationService.ignoreRow(
                rowId, request.getReason(), authentication.getName());
    }

    @PostMapping("/rows/{rowId}/reverse-created-payment")
    public ReconciliationRowResponseDTO reverseCreatedPayment(
            @PathVariable Long rowId,
            @Valid @RequestBody ReconciliationActionRequestDTO request,
            Authentication authentication) {
        return reconciliationService.reverseCreatedPayment(
                rowId, request.getReason(), authentication.getName());
    }

    @PostMapping("/batches/{batchId}/complete")
    public ReconciliationBatchResponseDTO completeBatch(
            @PathVariable Long batchId,
            Authentication authentication) {
        return reconciliationService.completeBatch(
                batchId, authentication.getName());
    }
}
