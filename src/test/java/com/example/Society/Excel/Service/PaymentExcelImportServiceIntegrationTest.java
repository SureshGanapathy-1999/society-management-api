
package com.example.Society.Excel.Service;

import com.example.Society.Config.MaintenanceApprovalStatus;
import com.example.Society.Config.PaymentMode;
import com.example.Society.Model.*;
import com.example.Society.Repository.*;
import com.example.Society.Excel.DTO.PaymentExcelPreviewResponseDTO;
import com.example.Society.Excel.DTO.PaymentExcelRowDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class PaymentExcelImportServiceIntegrationTest {

    @Autowired
    private PaymentExcelImportService paymentExcelImportService;

    @Autowired
    private SocietyRepository societyRepository;

    @Autowired
    private WingRepository wingRepository;

    @Autowired
    private FlatRepository flatRepository;

    @Autowired
    private MaintenanceRepository maintenanceRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentAllocationRepository paymentAllocationRepository;

    @MockitoBean
    private PaymentExcelParserService paymentExcelParserService;

    private String flat101;
    private String flat102;
    private String flat103;

    @BeforeEach
    void setUp() {

        String uniqueId = UUID.randomUUID().toString().substring(0, 8);

        // Create Society
        Society society = new Society();
        society.setSocietyCode("IT-" + uniqueId);
        society.setSocietyName("Integration Test Society");

        society = societyRepository.save(society);

        // Create Wing
        Wing wing = new Wing();
        wing.setWingName("A-" + uniqueId);
        wing.setSociety(society);

        wing = wingRepository.save(wing);

        // Create three flats
        flat101 = "101-" + uniqueId;
        flat102 = "102-" + uniqueId;
        flat103 = "103-" + uniqueId;

        Flat firstFlat = createFlat(flat101, wing);
        Flat secondFlat = createFlat(flat102, wing);
        Flat thirdFlat = createFlat(flat103, wing);

        // Create published maintenance bills only for first two flats
        createPublishedBill(firstFlat, "BILL-101-" + uniqueId);
        createPublishedBill(secondFlat, "BILL-102-" + uniqueId);

        // Flat 103 deliberately has no published maintenance bill
    }

    private Flat createFlat(String flatNumber, Wing wing) {

        Flat flat = new Flat();
        flat.setFlatNumber(flatNumber);
        flat.setFlatSqft(new BigDecimal("1000"));
        flat.setWing(wing);

        return flatRepository.save(flat);
    }

    private void createPublishedBill(Flat flat, String billNumber) {

        Maintenance maintenance = new Maintenance();

        maintenance.setBillNumber(billNumber);
        maintenance.setFlat(flat);
        maintenance.setBillMonth(LocalDate.now().getMonthValue());
        maintenance.setBillYear(LocalDate.now().getYear());
        maintenance.setMaintenanceCost(new BigDecimal("1000.00"));
        maintenance.setLateFee(BigDecimal.ZERO);
        maintenance.setTotalAmount(new BigDecimal("1000.00"));
        maintenance.setDueDate(LocalDate.now());
        maintenance.setApprovalStatus(MaintenanceApprovalStatus.PUBLISHED);

        maintenanceRepository.save(maintenance);
    }

    @Test
    void shouldRollbackAllPaymentsWhenLaterExcelRowFails() {

        // Arrange: create three valid Excel rows
        PaymentExcelRowDTO firstRow = createPaymentRow(
                flat101, "TXN-101", "1000.00"
        );

        PaymentExcelRowDTO secondRow = createPaymentRow(
                flat102, "TXN-102", "1000.00"
        );

        PaymentExcelRowDTO thirdRow = createPaymentRow(
                flat103, "TXN-103", "1000.00"
        );

        PaymentExcelPreviewResponseDTO preview =
                new PaymentExcelPreviewResponseDTO();

        preview.setInvalidRows(0);
        preview.setValidPayments(
                List.of(firstRow, secondRow, thirdRow)
        );

        when(paymentExcelParserService.parseExcelFile(any()))
                .thenReturn(preview);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "payments.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[]{1, 2, 3}
        );

        // Record database counts before import
        long paymentsBefore = paymentRepository.count();
        long allocationsBefore = paymentAllocationRepository.count();

        // Act: third row should fail because flat 103 has no published bill
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> paymentExcelImportService.confirmPayments(
                        file, "integration-test"
                )
        );

        // Assert: verify the expected failure
        assertEquals(
                "No published maintenance bills found for this flat",
                exception.getMessage()
        );

        // Assert: first two payments must also have been rolled back
        assertEquals(
                paymentsBefore,
                paymentRepository.count(),
                "Payments from earlier rows should have been rolled back"
        );

        assertEquals(
                allocationsBefore,
                paymentAllocationRepository.count(),
                "Payment allocations from earlier rows should have been rolled back"
        );
    }

    private PaymentExcelRowDTO createPaymentRow(
            String flatNumber,
            String transactionReference,
            String amount
    ) {

        PaymentExcelRowDTO row = new PaymentExcelRowDTO();

        row.setFlatNumber(flatNumber);
        row.setAmountPaid(new BigDecimal(amount));
        row.setPaymentMode(PaymentMode.CASH.name());
        row.setTransactionReference(transactionReference);
        row.setPaymentDate(LocalDate.now());
        row.setRemarks("Integration test payment");

        return row;
    }
}
