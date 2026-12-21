
package com.example.Society.Excel.Service;

import com.example.Society.Excel.DTO.PaymentExcelPreviewResponseDTO;
import com.example.Society.Repository.FlatRepository;
import com.example.Society.Repository.PaymentRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentExcelParserServiceTest {

    @Mock
    private FlatRepository flatRepository;

    @Mock
    private PaymentRepository paymentRepository;

    private PaymentExcelParserService parserService;

    private static final String[] HEADERS = {
            "Flat Number",
            "Amount Paid",
            "Payment Mode",
            "Transaction Reference",
            "Payment Date",
            "Remarks"
    };

    @BeforeEach
    void setUp() {

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-09T06:30:00Z"),
                ZoneId.of("Asia/Kolkata")
        );

        parserService = new PaymentExcelParserService(
                clock,
                flatRepository,
                paymentRepository
        );
    }

    // --------------------------------------------------
    // 1. VALID PAYMENT TEST
    // --------------------------------------------------

    @Test
    void shouldAcceptValidPaymentRow() throws Exception {

        mockValidPaymentRepositories();

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getTotalRows());
        assertEquals(1, response.getValidRows());
        assertEquals(0, response.getInvalidRows());

        assertEquals(1, response.getValidPayments().size());
        assertEquals(0, response.getErrors().size());
    }

    // --------------------------------------------------
    // 2. FLAT VALIDATION TESTS
    // --------------------------------------------------

    @Test
    void shouldRejectNonExistingFlat() throws Exception {

        when(flatRepository.existsByFlatNumber("999"))
                .thenReturn(false);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"999", "1500", "CASH", "TXN-999",
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());
        assertEquals(0, response.getValidRows());

        assertEquals(
                "Flat number does not exist",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    // --------------------------------------------------
    // 3. REQUIRED FIELD VALIDATION
    // --------------------------------------------------

    @Test
    void shouldRejectRowWithMissingRequiredField() throws Exception {

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"", "1500", "CASH", "TXN-001",
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());
        assertEquals(0, response.getValidRows());

        assertEquals(
                "Required fields are missing",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    // --------------------------------------------------
    // 4. PAYMENT MODE VALIDATION
    // --------------------------------------------------

    @Test
    void shouldRejectInvalidPaymentMode() throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "UPI", "TXN-001",
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());

        assertEquals(
                "Invalid payment mode. Allowed values: CASH, BANK_TRANSFER",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    // --------------------------------------------------
    // 5. AMOUNT VALIDATION
    // --------------------------------------------------

    @Test
    void shouldRejectZeroAmount() throws Exception {

        assertInvalidAmount("0");
    }

    @Test
    void shouldRejectNegativeAmount() throws Exception {

        assertInvalidAmount("-500");
    }

    @Test
    void shouldRejectNonNumericAmount() throws Exception {

        assertInvalidAmount("ABC");
    }

    private void assertInvalidAmount(String amount) throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", amount, "CASH", "TXN-001",
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());
        assertEquals(0, response.getValidRows());

        String expectedMessage = amount.equals("ABC")
                ? "Invalid amount"
                : "Amount must be greater than zero";

        assertEquals(
                expectedMessage,
                response.getErrors().get(0).getErrorMessage()
        );
    }

    // --------------------------------------------------
    // 6. TRANSACTION REFERENCE VALIDATION
    // --------------------------------------------------

    @Test
    void shouldRejectTransactionReferenceAlreadyInDatabase()
            throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        when(paymentRepository.existsByTransactionRefIgnoreCase("TXN-001"))
                .thenReturn(true);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());

        assertEquals(
                "Transaction reference already exists in the system",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    @Test
    void shouldRejectDuplicateReferenceWithinExcelFile()
            throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        when(flatRepository.existsByFlatNumber("102"))
                .thenReturn(true);

        when(paymentRepository.existsByTransactionRefIgnoreCase("TXN-001"))
                .thenReturn(false);

        when(paymentRepository.existsByTransactionRefIgnoreCase("txn-001"))
                .thenReturn(false);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "2026-12-08", "December collection"},
                        {"102", "2000", "CASH", "txn-001",
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(2, response.getTotalRows());
        assertEquals(1, response.getValidRows());
        assertEquals(1, response.getInvalidRows());

        assertEquals(
                "Duplicate transaction reference in Excel file",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    @Test
    void shouldRejectTransactionReferenceLongerThan100Characters()
            throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        String longReference = "A".repeat(101);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", longReference,
                                "2026-12-08", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());

        assertEquals(
                "Transaction reference cannot exceed 100 characters",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    // --------------------------------------------------
    // 7. PAYMENT DATE VALIDATION
    // --------------------------------------------------

    @Test
    void shouldRejectInvalidPaymentDate() throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "invalid-date", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());

        assertEquals(
                "Invalid payment date",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    @Test
    void shouldRejectFuturePaymentDate() throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "2026-12-10", "December collection"}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());

        assertEquals(
                "Payment date cannot be in future",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    // --------------------------------------------------
    // 8. REMARKS VALIDATION
    // --------------------------------------------------

    @Test
    void shouldRejectRemarksLongerThan500Characters() throws Exception {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        String longRemarks = "A".repeat(501);

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "2026-12-08", longRemarks}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getInvalidRows());

        assertEquals(
                "Remarks cannot exceed 500 characters",
                response.getErrors().get(0).getErrorMessage()
        );
    }

    // --------------------------------------------------
    // 9. BLANK ROW VALIDATION
    // --------------------------------------------------

    @Test
    void shouldIgnoreCompletelyBlankRows() throws Exception {

        mockValidPaymentRepositories();

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "2026-12-08", "December collection"},
                        {"", "", "", "", "", ""}
                }
        );

        PaymentExcelPreviewResponseDTO response =
                parserService.parseExcelFile(file);

        assertEquals(1, response.getTotalRows());
        assertEquals(1, response.getValidRows());
        assertEquals(0, response.getInvalidRows());
    }

    // --------------------------------------------------
    // 10. EXCEL FILE VALIDATION
    // --------------------------------------------------

    @Test
    void shouldRejectNullFile() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(null)
        );

        assertEquals("File is empty", exception.getMessage());
    }

    @Test
    void shouldRejectEmptyFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "payments.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[0]
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(file)
        );

        assertEquals("File is empty", exception.getMessage());
    }

    @Test
    void shouldRejectUnsupportedFileExtension() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "payments.csv",
                "text/csv",
                "test".getBytes()
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(file)
        );

        assertEquals(
                "Only .xlsx Excel files are supported",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectExcelFileWithoutWorksheets() throws Exception {

        MockMultipartFile file = createExcelWithoutWorksheet();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(file)
        );

        assertEquals(
                "Excel file contains no worksheets",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectEmptyWorksheet() throws Exception {

        MockMultipartFile file = createExcelWithEmptyWorksheet();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(file)
        );

        assertEquals(
                "Excel worksheet is empty",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectMissingHeaderRow() throws Exception {

        MockMultipartFile file = createExcelWithoutHeaderRow();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(file)
        );

        assertEquals(
                "Excel header row is missing",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectInvalidExcelHeader() throws Exception {

        String[] invalidHeaders = HEADERS.clone();
        invalidHeaders[0] = "Apartment Number";

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                invalidHeaders,
                new String[][]{
                        {"101", "1500", "CASH", "TXN-001",
                                "2026-12-08", "December collection"}
                }
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(file)
        );

        assertEquals(
                "Invalid Excel header at column 1. Expected: Flat Number",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectExcelWithoutPaymentRecords() throws Exception {

        MockMultipartFile file = createExcelFile(
                "payments.xlsx",
                HEADERS,
                new String[0][]
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> parserService.parseExcelFile(file)
        );

        assertEquals(
                "Excel file contains no payment records",
                exception.getMessage()
        );
    }

    // --------------------------------------------------
    // COMMON MOCKITO HELPER
    // --------------------------------------------------

    private void mockValidPaymentRepositories() {

        when(flatRepository.existsByFlatNumber("101"))
                .thenReturn(true);

        when(paymentRepository.existsByTransactionRefIgnoreCase("TXN-001"))
                .thenReturn(false);
    }

    // --------------------------------------------------
    // EXCEL CREATION HELPERS
    // --------------------------------------------------

    private MockMultipartFile createExcelFile(
            String fileName,
            String[] headers,
            String[][] paymentRows) throws Exception {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Payments");

            Row headerRow = sheet.createRow(0);

            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }

            for (int i = 0; i < paymentRows.length; i++) {

                Row paymentRow = sheet.createRow(i + 1);

                for (int j = 0; j < paymentRows[i].length; j++) {
                    paymentRow.createCell(j)
                            .setCellValue(paymentRows[i][j]);
                }
            }

            workbook.write(outputStream);

            return new MockMultipartFile(
                    "file",
                    fileName,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    outputStream.toByteArray()
            );
        }
    }

    private MockMultipartFile createExcelWithoutWorksheet()
            throws Exception {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

            workbook.write(outputStream);

            return createMultipartFile(outputStream);
        }
    }

    private MockMultipartFile createExcelWithEmptyWorksheet()
            throws Exception {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

            workbook.createSheet("Payments");

            workbook.write(outputStream);

            return createMultipartFile(outputStream);
        }
    }

    private MockMultipartFile createExcelWithoutHeaderRow()
            throws Exception {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Payments");

            // Create a row after row 0, leaving the header row missing.
            sheet.createRow(1);

            workbook.write(outputStream);

            return createMultipartFile(outputStream);
        }
    }

    private MockMultipartFile createMultipartFile(
            ByteArrayOutputStream outputStream) {

        return new MockMultipartFile(
                "file",
                "payments.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                outputStream.toByteArray()
        );
    }
}
