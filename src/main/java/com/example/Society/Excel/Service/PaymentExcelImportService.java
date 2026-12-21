package com.example.Society.Excel.Service;

import com.example.Society.Config.PaymentMode;
import com.example.Society.DTO.PaymentRequestDTO;
import com.example.Society.DTO.PaymentResponseDTO;
import com.example.Society.Excel.DTO.PaymentExcelPreviewResponseDTO;
import com.example.Society.Repository.FlatRepository;
import com.example.Society.Service.PaymentService;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.example.Society.Excel.DTO.PaymentExcelRowDTO;
import com.example.Society.Model.Flat;
import jakarta.transaction.Transactional;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter

@Service
public class PaymentExcelImportService {

    private final PaymentExcelParserService paymentExcelParserService;
    private final FlatRepository flatRepository;
    private final PaymentService paymentService;

    public PaymentExcelImportService(
            PaymentExcelParserService paymentExcelParserService,
            FlatRepository flatRepository,
            PaymentService paymentService) {

        this.paymentExcelParserService = paymentExcelParserService;
        this.flatRepository = flatRepository;
        this.paymentService = paymentService;
    }


    public PaymentExcelPreviewResponseDTO previewPayments(MultipartFile file) {

        return paymentExcelParserService.parseExcelFile(file);
    }


    @Transactional
    public List<PaymentResponseDTO> confirmPayments(
            MultipartFile file,
            String receivedBy) {

        // Parse and validate the Excel file again.
        PaymentExcelPreviewResponseDTO preview =
                paymentExcelParserService.parseExcelFile(file);

        // Reject the entire import if any row is invalid.
        if (preview.getInvalidRows() > 0) {
            throw new IllegalArgumentException(
                    "Excel contains invalid rows. Please correct them before importing."
            );
        }

        if (preview.getValidPayments().isEmpty()) {
            throw new IllegalArgumentException(
                    "Excel file contains no valid payment records."
            );
        }

        List<PaymentResponseDTO> paymentResponses = new ArrayList<>();

        for (PaymentExcelRowDTO row : preview.getValidPayments()) {

            // Find the flat using its flat number.
            Flat flat = flatRepository.findByFlatNumber(row.getFlatNumber())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Flat not found: " + row.getFlatNumber()
                    ));

            // Convert Excel row into the existing payment request DTO.
            PaymentRequestDTO request = new PaymentRequestDTO();

            request.setFlatId(flat.getId());
            request.setAmountPaid(row.getAmountPaid());
            request.setPaymentMode(
                    PaymentMode.valueOf(row.getPaymentMode())
            );
            request.setTransactionRef(row.getTransactionReference());
            request.setPaymentDate(row.getPaymentDate());
            request.setRemarks(row.getRemarks());

            // Reuse existing payment and FIFO allocation logic.
            PaymentResponseDTO response =
                    paymentService.recordOfflinePayment(request, receivedBy);

            paymentResponses.add(response);
        }

        return paymentResponses;
    }




}
