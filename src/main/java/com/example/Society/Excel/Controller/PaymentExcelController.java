package com.example.Society.Excel.Controller;

import com.example.Society.Excel.DTO.PaymentExcelPreviewResponseDTO;
import com.example.Society.Excel.Service.PaymentExcelImportService;
import com.example.Society.DTO.PaymentResponseDTO;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/payment/excel")
public class PaymentExcelController {

    private final PaymentExcelImportService paymentExcelImportService;

    public PaymentExcelController(
            PaymentExcelImportService paymentExcelImportService) {
        this.paymentExcelImportService = paymentExcelImportService;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PostMapping(
            value = "/preview",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public PaymentExcelPreviewResponseDTO previewPayments(
            @RequestParam("file") MultipartFile file) {

        return paymentExcelImportService.previewPayments(file);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PostMapping(
            value = "/confirm",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @ResponseStatus(HttpStatus.CREATED)
    public List<PaymentResponseDTO> confirmPayments(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {

        return paymentExcelImportService.confirmPayments(
                file,
                authentication.getName()
        );
    }
}

