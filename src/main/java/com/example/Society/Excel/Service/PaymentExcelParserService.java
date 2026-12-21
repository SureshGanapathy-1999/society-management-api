
package com.example.Society.Excel.Service;

import com.example.Society.Excel.DTO.PaymentExcelPreviewResponseDTO;
import com.example.Society.Excel.DTO.PaymentExcelRowDTO;
import com.example.Society.Excel.DTO.PaymentExcelRowErrorDTO;
import com.example.Society.Repository.FlatRepository;
import com.example.Society.Repository.PaymentRepository;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class PaymentExcelParserService {

    private final Clock clock;
    private final FlatRepository flatRepository;
    private final PaymentRepository paymentRepository;

    public PaymentExcelParserService(
            Clock clock,
            FlatRepository flatRepository,
            PaymentRepository paymentRepository) {

        this.clock = clock;
        this.flatRepository = flatRepository;
        this.paymentRepository = paymentRepository;
    }

    public PaymentExcelPreviewResponseDTO parseExcelFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        String fileName = file.getOriginalFilename();

        if (fileName == null ||
                !fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new IllegalArgumentException(
                    "Only .xlsx Excel files are supported"
            );
        }

        List<PaymentExcelRowDTO> paymentList = new ArrayList<>();
        List<PaymentExcelRowErrorDTO> errorList = new ArrayList<>();

        int totalRows = 0;

        Set<String> transactionReferences = new HashSet<>();

        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {

            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException(
                        "Excel file contains no worksheets"
                );
            }

            Sheet sheet = workbook.getSheetAt(0);

            if (sheet.getPhysicalNumberOfRows() == 0) {
                throw new IllegalArgumentException(
                        "Excel worksheet is empty"
                );
            }

            Row headerRow = sheet.getRow(0);

            if (headerRow == null) {
                throw new IllegalArgumentException(
                        "Excel header row is missing"
                );
            }

            DataFormatter formatter = new DataFormatter();

            List<String> expectedHeaders = List.of(
                    "Flat Number",
                    "Amount Paid",
                    "Payment Mode",
                    "Transaction Reference",
                    "Payment Date",
                    "Remarks"
            );

            // Validate Excel headers
            for (int i = 0; i < expectedHeaders.size(); i++) {

                String actualHeader =
                        formatter.formatCellValue(
                                headerRow.getCell(i)
                        ).trim();

                if (!expectedHeaders.get(i).equalsIgnoreCase(actualHeader)) {
                    throw new IllegalArgumentException(
                            "Invalid Excel header at column " + (i + 1)
                                    + ". Expected: " + expectedHeaders.get(i)
                    );
                }
            }

            if (sheet.getLastRowNum() < 1) {
                throw new IllegalArgumentException(
                        "Excel file contains no payment records"
                );
            }

            // Process payment rows
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {

                Row paymentRow = sheet.getRow(i);

                int excelRowNumber = i + 1;

                if (paymentRow == null) {
                    continue;
                }

                // Skip completely blank rows
                boolean isBlankRow = true;

                for (int cellIndex = 0; cellIndex < 6; cellIndex++) {

                    String cellValue =
                            formatter.formatCellValue(
                                    paymentRow.getCell(cellIndex)
                            ).trim();

                    if (!cellValue.isBlank()) {
                        isBlankRow = false;
                        break;
                    }
                }

                if (isBlankRow) {
                    continue;
                }

                totalRows++;

                // Read Excel values
                String flatNumber =
                        formatter.formatCellValue(
                                paymentRow.getCell(0)
                        ).trim();

                String amountValue =
                        formatter.formatCellValue(
                                paymentRow.getCell(1)
                        ).trim();

                String paymentModeValue =
                        formatter.formatCellValue(
                                paymentRow.getCell(2)
                        ).trim().toUpperCase(Locale.ROOT);

                String transactionReference =
                        formatter.formatCellValue(
                                paymentRow.getCell(3)
                        ).trim();

                Cell paymentDateCell = paymentRow.getCell(4);

                // Validate mandatory fields
                if (flatNumber.isBlank()
                        || amountValue.isBlank()
                        || paymentModeValue.isBlank()
                        || paymentDateCell == null
                        || transactionReference.isBlank()) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Required fields are missing"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Validate flat number
                if (!flatRepository.existsByFlatNumber(flatNumber)) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Flat number does not exist"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Validate payment mode
                if (!paymentModeValue.equals("CASH")
                        && !paymentModeValue.equals("BANK_TRANSFER")) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Invalid payment mode. Allowed values: CASH, BANK_TRANSFER"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Parse amount
                BigDecimal amountPaid;

                try {
                    amountPaid = new BigDecimal(amountValue);

                    if (amountPaid.compareTo(BigDecimal.ZERO) <= 0) {

                        PaymentExcelRowErrorDTO errorDTO =
                                new PaymentExcelRowErrorDTO();

                        errorDTO.setRowNumber(excelRowNumber);
                        errorDTO.setFlatNumber(flatNumber);
                        errorDTO.setErrorMessage(
                                "Amount must be greater than zero"
                        );

                        errorList.add(errorDTO);
                        continue;
                    }

                } catch (NumberFormatException e) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage("Invalid amount");

                    errorList.add(errorDTO);
                    continue;
                }

                // Validate transaction reference length
                if (transactionReference.length() > 100) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Transaction reference cannot exceed 100 characters"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Parse payment date
                LocalDate paymentDate;

                if (paymentDateCell.getCellType() == CellType.NUMERIC
                        && DateUtil.isCellDateFormatted(paymentDateCell)) {

                    paymentDate = paymentDateCell
                            .getLocalDateTimeCellValue()
                            .toLocalDate();

                } else if (paymentDateCell.getCellType() == CellType.STRING) {

                    String dateValue =
                            paymentDateCell.getStringCellValue().trim();

                    try {
                        paymentDate = LocalDate.parse(dateValue);

                    } catch (DateTimeParseException e) {

                        PaymentExcelRowErrorDTO errorDTO =
                                new PaymentExcelRowErrorDTO();

                        errorDTO.setRowNumber(excelRowNumber);
                        errorDTO.setFlatNumber(flatNumber);
                        errorDTO.setErrorMessage("Invalid payment date");

                        errorList.add(errorDTO);
                        continue;
                    }

                } else {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage("Invalid payment date");

                    errorList.add(errorDTO);
                    continue;
                }

                // Validate future payment date
                LocalDate today = LocalDate.now(clock);

                if (paymentDate.isAfter(today)) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Payment date cannot be in future"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Read remarks
                String remarks =
                        formatter.formatCellValue(
                                paymentRow.getCell(5)
                        ).trim();

                if (remarks.length() > 500) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Remarks cannot exceed 500 characters"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Check duplicate transaction reference in database
                if (paymentRepository.existsByTransactionRefIgnoreCase(
                        transactionReference)) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Transaction reference already exists in the system"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Check duplicate transaction reference within Excel file
                String normalizedReference =
                        transactionReference.toUpperCase(Locale.ROOT);

                if (!transactionReferences.add(normalizedReference)) {

                    PaymentExcelRowErrorDTO errorDTO =
                            new PaymentExcelRowErrorDTO();

                    errorDTO.setRowNumber(excelRowNumber);
                    errorDTO.setFlatNumber(flatNumber);
                    errorDTO.setErrorMessage(
                            "Duplicate transaction reference in Excel file"
                    );

                    errorList.add(errorDTO);
                    continue;
                }

                // Create payment DTO
                PaymentExcelRowDTO paymentDTO =
                        new PaymentExcelRowDTO();

                paymentDTO.setFlatNumber(flatNumber);
                paymentDTO.setAmountPaid(amountPaid);
                paymentDTO.setPaymentMode(paymentModeValue);
                paymentDTO.setTransactionReference(
                        transactionReference
                );
                paymentDTO.setPaymentDate(paymentDate);
                paymentDTO.setRemarks(remarks);

                paymentList.add(paymentDTO);
            }

        } catch (IOException e) {

            throw new IllegalArgumentException(
                    "Unable to read Excel file", e
            );
        }

        // Prepare preview response
        PaymentExcelPreviewResponseDTO responseDTO =
                new PaymentExcelPreviewResponseDTO();

        responseDTO.setTotalRows(totalRows);
        responseDTO.setValidRows(paymentList.size());
        responseDTO.setInvalidRows(errorList.size());
        responseDTO.setValidPayments(paymentList);
        responseDTO.setErrors(errorList);

        return responseDTO;
    }
}
