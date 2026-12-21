
package com.example.Society.Excel.Service;

import com.example.Society.Config.PaymentMode;
import com.example.Society.DTO.PaymentRequestDTO;
import com.example.Society.DTO.PaymentResponseDTO;
import com.example.Society.Excel.DTO.PaymentExcelPreviewResponseDTO;
import com.example.Society.Excel.DTO.PaymentExcelRowDTO;
import com.example.Society.Model.Flat;
import com.example.Society.Repository.FlatRepository;
import com.example.Society.Service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentExcelImportServiceTest {

    @Mock
    private PaymentExcelParserService paymentExcelParserService;

    @Mock
    private FlatRepository flatRepository;

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private PaymentExcelImportService paymentExcelImportService;

    private MultipartFile excelFile;

    @BeforeEach
    void setUp() {
        excelFile = new MockMultipartFile(
                "file",
                "payments.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "test content".getBytes()
        );
    }

    // 1. Preview should delegate to parser service
    @Test
    void previewPayments_ShouldReturnParserResponse() {

        PaymentExcelPreviewResponseDTO expectedResponse =
                new PaymentExcelPreviewResponseDTO();

        when(paymentExcelParserService.parseExcelFile(excelFile))
                .thenReturn(expectedResponse);

        PaymentExcelPreviewResponseDTO actualResponse =
                paymentExcelImportService.previewPayments(excelFile);

        assertSame(expectedResponse, actualResponse);

        verify(paymentExcelParserService, times(1))
                .parseExcelFile(excelFile);

        verifyNoInteractions(flatRepository, paymentService);
    }

    // 2. Import should reject Excel containing invalid rows
    @Test
    void confirmPayments_ShouldRejectInvalidRows() {

        PaymentExcelPreviewResponseDTO preview =
                new PaymentExcelPreviewResponseDTO();

        preview.setInvalidRows(1);
        preview.setValidPayments(List.of());

        when(paymentExcelParserService.parseExcelFile(excelFile))
                .thenReturn(preview);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> paymentExcelImportService.confirmPayments(
                        excelFile, "admin"
                )
        );

        assertEquals(
                "Excel contains invalid rows. Please correct them before importing.",
                exception.getMessage()
        );

        verify(paymentExcelParserService, times(1))
                .parseExcelFile(excelFile);

        verifyNoInteractions(flatRepository, paymentService);
    }

    // 3. Import should reject an Excel file with no valid payments
    @Test
    void confirmPayments_ShouldRejectEmptyPaymentList() {

        PaymentExcelPreviewResponseDTO preview =
                new PaymentExcelPreviewResponseDTO();

        preview.setInvalidRows(0);
        preview.setValidPayments(List.of());

        when(paymentExcelParserService.parseExcelFile(excelFile))
                .thenReturn(preview);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> paymentExcelImportService.confirmPayments(
                        excelFile, "admin"
                )
        );

        assertEquals(
                "Excel file contains no valid payment records.",
                exception.getMessage()
        );

        verify(paymentExcelParserService, times(1))
                .parseExcelFile(excelFile);

        verifyNoInteractions(flatRepository, paymentService);
    }

    // 4. Valid Excel rows should be converted into payment requests
    @Test
    void confirmPayments_ShouldRecordValidPayments() {

        PaymentExcelRowDTO row = createPaymentRow(
                "101",
                "5000.00",
                "CASH",
                "TXN-001"
        );

        PaymentExcelPreviewResponseDTO preview =
                new PaymentExcelPreviewResponseDTO();

        preview.setInvalidRows(0);
        preview.setValidPayments(List.of(row));

        Flat flat = new Flat();
        flat.setId(1L);

        PaymentResponseDTO expectedResponse =
                new PaymentResponseDTO();

        when(paymentExcelParserService.parseExcelFile(excelFile))
                .thenReturn(preview);

        when(flatRepository.findByFlatNumber("101"))
                .thenReturn(Optional.of(flat));

        when(paymentService.recordOfflinePayment(
                any(PaymentRequestDTO.class),
                eq("admin")
        )).thenReturn(expectedResponse);

        List<PaymentResponseDTO> actualResponses =
                paymentExcelImportService.confirmPayments(
                        excelFile, "admin"
                );

        assertEquals(1, actualResponses.size());
        assertSame(expectedResponse, actualResponses.get(0));

        ArgumentCaptor<PaymentRequestDTO> requestCaptor =
                ArgumentCaptor.forClass(PaymentRequestDTO.class);

        verify(paymentService, times(1))
                .recordOfflinePayment(requestCaptor.capture(), eq("admin"));

        PaymentRequestDTO capturedRequest = requestCaptor.getValue();

        assertEquals(1L, capturedRequest.getFlatId());
        assertEquals(
                new BigDecimal("5000.00"),
                capturedRequest.getAmountPaid()
        );
        assertEquals(PaymentMode.CASH, capturedRequest.getPaymentMode());
        assertEquals("TXN-001", capturedRequest.getTransactionRef());
        assertEquals(
                LocalDate.of(2026, 12, 1),
                capturedRequest.getPaymentDate()
        );

        verify(flatRepository, times(1))
                .findByFlatNumber("101");
    }

    // 5. Import should stop if a flat does not exist
    @Test
    void confirmPayments_ShouldRejectWhenFlatDoesNotExist() {

        PaymentExcelRowDTO row = createPaymentRow(
                "999",
                "5000.00",
                "CASH",
                "TXN-999"
        );

        PaymentExcelPreviewResponseDTO preview =
                new PaymentExcelPreviewResponseDTO();

        preview.setInvalidRows(0);
        preview.setValidPayments(List.of(row));

        when(paymentExcelParserService.parseExcelFile(excelFile))
                .thenReturn(preview);

        when(flatRepository.findByFlatNumber("999"))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> paymentExcelImportService.confirmPayments(
                        excelFile, "admin"
                )
        );

        assertEquals("Flat not found: 999", exception.getMessage());

        verify(flatRepository, times(1))
                .findByFlatNumber("999");

        verifyNoInteractions(paymentService);
    }

    // Helper method to create Excel payment rows
    private PaymentExcelRowDTO createPaymentRow(
            String flatNumber,
            String amount,
            String paymentMode,
            String transactionReference) {

        PaymentExcelRowDTO row = new PaymentExcelRowDTO();

        row.setFlatNumber(flatNumber);
        row.setAmountPaid(new BigDecimal(amount));
        row.setPaymentMode(paymentMode);
        row.setTransactionReference(transactionReference);
        row.setPaymentDate(LocalDate.of(2026, 12, 1));
        row.setRemarks("December maintenance");

        return row;
    }
}
