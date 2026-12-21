package com.example.Society.Controller;

import com.example.Society.DTO.PaymentReceiptResponseDTO;
import com.example.Society.Service.PaymentReceiptService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;

@RestController
@RequestMapping("/api/receipts")
public class PaymentReceiptController {

    private final PaymentReceiptService receiptService;

    public PaymentReceiptController(PaymentReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @GetMapping
    public List<PaymentReceiptResponseDTO> getAllReceipts() {
        return receiptService.getAll();
    }

    @PreAuthorize("hasRole('MEMBER')")
    @GetMapping("/my-receipts")
    public List<PaymentReceiptResponseDTO> getMyReceipts(Authentication authentication) {
        return receiptService.getMyReceipts(authentication.getName());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN', 'MEMBER')")
    @GetMapping("/payment/{paymentId}")
    public List<PaymentReceiptResponseDTO> getReceiptsByPayment(
            @PathVariable Long paymentId, Authentication authentication) {
        return receiptService.getByPaymentId(
                paymentId, authentication.getName(), isPrivileged(authentication));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN', 'MEMBER')")
    @GetMapping("/{receiptId}")
    public PaymentReceiptResponseDTO getReceipt(
            @PathVariable Long receiptId, Authentication authentication) {
        return receiptService.getById(
                receiptId, authentication.getName(), isPrivileged(authentication));
    }

    private boolean isPrivileged(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_ADMIN")
                        || role.equals("ROLE_SOCIETY_ADMIN"));
    }
}
