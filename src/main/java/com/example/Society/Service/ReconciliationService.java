package com.example.Society.Service;

import com.example.Society.Config.PaymentMode;
import com.example.Society.Config.ReconciliationBatchStatus;
import com.example.Society.Config.ReconciliationRowStatus;
import com.example.Society.DTO.*;
import com.example.Society.Exception.ResourceNotFoundException;
import com.example.Society.Model.*;
import com.example.Society.Repository.*;
import jakarta.transaction.Transactional;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Service
public class ReconciliationService {

    private final ReconciliationBatchRepository batchRepository;
    private final ReconciliationRowRepository rowRepository;
    private final ReconciliationAuditRepository auditRepository;
    private final SocietyRepository societyRepository;
    private final PaymentRepository paymentRepository;
    private final FlatRepository flatRepository;
    private final PaymentService paymentService;

    public ReconciliationService(
            ReconciliationBatchRepository batchRepository,
            ReconciliationRowRepository rowRepository,
            ReconciliationAuditRepository auditRepository,
            SocietyRepository societyRepository,
            PaymentRepository paymentRepository,
            FlatRepository flatRepository,
            PaymentService paymentService) {
        this.batchRepository = batchRepository;
        this.rowRepository = rowRepository;
        this.auditRepository = auditRepository;
        this.societyRepository = societyRepository;
        this.paymentRepository = paymentRepository;
        this.flatRepository = flatRepository;
        this.paymentService = paymentService;
    }

    @Transactional
    public ReconciliationBatchResponseDTO importStatement(
            MultipartFile file, Long societyId, String username) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please upload a non-empty Excel file");
        }
        String filename = file.getOriginalFilename() == null
                ? "statement.xlsx" : file.getOriginalFilename();
        if (!filename.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new IllegalArgumentException("Only .xlsx files are supported");
        }

        Society society = societyRepository.findById(societyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Society not found with id: " + societyId));

        List<StatementLine> lines = parseStatement(file);

        ReconciliationBatch batch = new ReconciliationBatch();
        batch.setFileName(filename);
        batch.setSociety(society);
        batch.setImportedBy(username);
        batch.setImportedAt(LocalDateTime.now());
        batch.setStatus(ReconciliationBatchStatus.OPEN);
        batch = batchRepository.save(batch);

        Set<String> seenReferences = new HashSet<>();

        for (StatementLine line : lines) {
            ReconciliationRow row = new ReconciliationRow();
            row.setBatch(batch);
            row.setRowNumber(line.rowNumber);
            row.setTransactionReference(line.reference);
            row.setTransactionDate(line.date);
            row.setAmount(line.amount);
            row.setDescription(line.description);

            String normalizedReference = line.reference == null
                    ? "" : line.reference.trim().toLowerCase(Locale.ROOT);

            if (normalizedReference.isBlank()) {
                row.setStatus(ReconciliationRowStatus.UNMATCHED);
            } else if (!seenReferences.add(normalizedReference)) {
                row.setStatus(ReconciliationRowStatus.DUPLICATE);
            } else {
                Optional<Payment> payment =
                        paymentRepository.findByTransactionRefIgnoreCase(line.reference.trim());

                if (payment.isEmpty()) {
                    row.setStatus(ReconciliationRowStatus.UNMATCHED);
                } else {
                    row.setMatchedPayment(payment.get());
                    if (payment.get().getAmountPaid().compareTo(line.amount) == 0) {
                        row.setStatus(ReconciliationRowStatus.MATCHED);
                    } else {
                        row.setStatus(ReconciliationRowStatus.AMOUNT_MISMATCH);
                    }
                }
            }
            rowRepository.save(row);
        }

        return getBatch(batch.getId());
    }

    @Transactional
    public ReconciliationBatchResponseDTO getBatch(Long batchId) {
        ReconciliationBatch batch = getBatchEntity(batchId);
        List<ReconciliationRow> rows =
                rowRepository.findByBatchIdOrderByRowNumberAsc(batchId);
        return mapBatch(batch, rows);
    }

    @Transactional
    public List<ReconciliationBatchResponseDTO> getBatches(Long societyId) {
        return batchRepository.findBySocietyIdOrderByImportedAtDesc(societyId)
                .stream()
                .map(batch -> mapBatch(
                        batch,
                        rowRepository.findByBatchIdOrderByRowNumberAsc(batch.getId())))
                .toList();
    }

    @Transactional
    public List<ReconciliationAuditResponseDTO> getAuditHistory(Long rowId) {
        getRowEntity(rowId);
        return auditRepository.findByReconciliationRowIdOrderByPerformedAtAsc(rowId)
                .stream()
                .map(audit -> {
                    ReconciliationAuditResponseDTO dto =
                            new ReconciliationAuditResponseDTO();
                    dto.setId(audit.getId());
                    dto.setReconciliationRowId(rowId);
                    dto.setAction(audit.getAction());
                    dto.setReason(audit.getReason());
                    dto.setPerformedBy(audit.getPerformedBy());
                    dto.setPerformedAt(audit.getPerformedAt());
                    return dto;
                })
                .toList();
    }

    @Transactional
    public ReconciliationRowResponseDTO manuallyMatch(
            Long rowId, Long paymentId, String reason, String username) {

        requireReason(reason);
        ReconciliationRow row = getRowEntity(rowId);
        if (row.getStatus() != ReconciliationRowStatus.UNMATCHED
                && row.getStatus() != ReconciliationRowStatus.AMOUNT_MISMATCH) {
            throw new IllegalArgumentException(
                    "Only unmatched or mismatched rows can be manually matched");
        }

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found with id: " + paymentId));

        if (payment.getPaymentStatus().name().equals("CANCELLED")) {
            throw new IllegalArgumentException("Cancelled payments cannot be matched");
        }

        row.setMatchedPayment(payment);
        row.setResolutionReason(reason.trim());
        row.setResolvedBy(username);
        row.setResolvedAt(LocalDateTime.now());

        if (payment.getAmountPaid().compareTo(row.getAmount()) == 0) {
            row.setStatus(ReconciliationRowStatus.MATCHED);
            audit(row, "MANUAL_MATCH", reason, username);
        } else {
            row.setStatus(ReconciliationRowStatus.AMOUNT_MISMATCH);
            audit(row, "MANUAL_MATCH_AMOUNT_MISMATCH", reason, username);
        }

        return mapRow(rowRepository.save(row));
    }

    @Transactional
    public ReconciliationRowResponseDTO acceptDifference(
            Long rowId, String reason, String username) {

        requireReason(reason);
        ReconciliationRow row = getRowEntity(rowId);
        if (row.getStatus() != ReconciliationRowStatus.AMOUNT_MISMATCH) {
            throw new IllegalArgumentException(
                    "Only amount-mismatch rows can be accepted with a difference");
        }

        row.setStatus(ReconciliationRowStatus.RECONCILED_WITH_DIFFERENCE);
        row.setResolutionReason(reason.trim());
        row.setResolvedBy(username);
        row.setResolvedAt(LocalDateTime.now());
        audit(row, "ACCEPTED_AMOUNT_DIFFERENCE", reason, username);
        return mapRow(rowRepository.save(row));
    }

    @Transactional
    public ReconciliationRowResponseDTO createPaymentForUnmatchedRow(
            Long rowId, ReconciliationCreatePaymentRequestDTO request,
            String username) {

        requireReason(request.getReason());
        ReconciliationRow row = getRowEntity(rowId);
        if (row.getStatus() != ReconciliationRowStatus.UNMATCHED) {
            throw new IllegalArgumentException(
                    "A payment can only be created for an unmatched statement row");
        }
        if (row.getTransactionReference() == null
                || row.getTransactionReference().isBlank()) {
            throw new IllegalArgumentException(
                    "A transaction reference is required before creating a payment");
        }
        if (paymentRepository.existsByTransactionRefIgnoreCase(
                row.getTransactionReference().trim())) {
            throw new IllegalArgumentException(
                    "This transaction reference is already recorded");
        }

        Flat flat = flatRepository.findById(request.getFlatId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Flat not found with id: " + request.getFlatId()));

        // Prevent linking a statement batch to a flat in another society.
        if (!flat.getWing().getSociety().getId()
                .equals(row.getBatch().getSociety().getId())) {
            throw new IllegalArgumentException(
                    "Selected flat does not belong to the batch society");
        }

        PaymentRequestDTO paymentRequest = new PaymentRequestDTO();
        paymentRequest.setFlatId(flat.getId());
        paymentRequest.setAmountPaid(row.getAmount());
        paymentRequest.setPaymentMode(PaymentMode.BANK_TRANSFER);
        paymentRequest.setTransactionRef(row.getTransactionReference().trim());
        paymentRequest.setPaymentDate(
                row.getTransactionDate() == null
                        ? LocalDate.now() : row.getTransactionDate());
        paymentRequest.setRemarks(
                "Created from bank reconciliation batch "
                        + row.getBatch().getId() + ". " + request.getReason().trim());

        PaymentResponseDTO created =
                paymentService.recordReconciliationPayment(paymentRequest, username);

        Payment payment = paymentRepository.findById(created.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Created payment could not be reloaded"));

        row.setCreatedPayment(payment);
        row.setStatus(ReconciliationRowStatus.PAYMENT_CREATED);
        row.setResolutionReason(request.getReason().trim());
        row.setResolvedBy(username);
        row.setResolvedAt(LocalDateTime.now());
        audit(row, "PAYMENT_CREATED_AFTER_VERIFICATION",
                request.getReason(), username);

        return mapRow(rowRepository.save(row));
    }

    @Transactional
    public ReconciliationRowResponseDTO ignoreRow(
            Long rowId, String reason, String username) {

        requireReason(reason);
        ReconciliationRow row = getRowEntity(rowId);
        if (row.getStatus() == ReconciliationRowStatus.PAYMENT_CREATED
                || row.getStatus() == ReconciliationRowStatus.REVERSED) {
            throw new IllegalArgumentException(
                    "A created or reversed payment row cannot be ignored");
        }

        row.setStatus(ReconciliationRowStatus.IGNORED);
        row.setResolutionReason(reason.trim());
        row.setResolvedBy(username);
        row.setResolvedAt(LocalDateTime.now());
        audit(row, "ROW_IGNORED", reason, username);
        return mapRow(rowRepository.save(row));
    }

    @Transactional
    public ReconciliationRowResponseDTO reverseCreatedPayment(
            Long rowId, String reason, String username) {

        requireReason(reason);
        ReconciliationRow row = getRowEntity(rowId);
        if (row.getStatus() != ReconciliationRowStatus.PAYMENT_CREATED
                || row.getCreatedPayment() == null) {
            throw new IllegalArgumentException(
                    "This row does not contain a reconciliation-created payment");
        }

        paymentService.reverseReconciliationPayment(
                row.getCreatedPayment().getId(), reason.trim());

        row.setStatus(ReconciliationRowStatus.REVERSED);
        row.setResolutionReason(reason.trim());
        row.setResolvedBy(username);
        row.setResolvedAt(LocalDateTime.now());
        audit(row, "RECONCILIATION_PAYMENT_REVERSED", reason, username);
        return mapRow(rowRepository.save(row));
    }

    @Transactional
    public ReconciliationBatchResponseDTO completeBatch(
            Long batchId, String username) {

        ReconciliationBatch batch = getBatchEntity(batchId);
        List<ReconciliationRow> rows =
                rowRepository.findByBatchIdOrderByRowNumberAsc(batchId);

        boolean hasOpenRows = rows.stream().anyMatch(row ->
                row.getStatus() == ReconciliationRowStatus.UNMATCHED
                        || row.getStatus() == ReconciliationRowStatus.AMOUNT_MISMATCH
                        || row.getStatus() == ReconciliationRowStatus.DUPLICATE);

        if (hasOpenRows) {
            throw new IllegalArgumentException(
                    "Resolve or ignore all unmatched, mismatched and duplicate rows before completing the batch");
        }

        batch.setStatus(ReconciliationBatchStatus.COMPLETED);
        batchRepository.save(batch);
        return mapBatch(batch, rows);
    }

    private List<StatementLine> parseStatement(MultipartFile file) {
        List<StatementLine> lines = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("Excel workbook has no sheets");
            }

            Sheet sheet = workbook.getSheetAt(0);
            if (sheet.getPhysicalNumberOfRows() < 2) {
                throw new IllegalArgumentException(
                        "Statement must contain a header and at least one data row");
            }

            Row header = sheet.getRow(sheet.getFirstRowNum());
            Map<String, Integer> columns = new HashMap<>();
            DataFormatter formatter = new DataFormatter();

            for (Cell cell : header) {
                String key = normalize(formatter.formatCellValue(cell));
                if (!key.isBlank()) {
                    columns.put(key, cell.getColumnIndex());
                }
            }

            int referenceColumn = findColumn(columns,
                    "transactionreference", "transactionref", "reference", "utr", "utrnumber");
            int dateColumn = findColumn(columns,
                    "transactiondate", "date", "valuedate");
            int amountColumn = findColumn(columns,
                    "amount", "credit", "creditamount", "deposit");
            int descriptionColumn = findColumn(columns,
                    "description", "narration", "remarks", "particulars");

            if (referenceColumn < 0 || amountColumn < 0) {
                throw new IllegalArgumentException(
                        "Required headers not found. Include Transaction Reference and Amount. "
                                + "Optional headers: Transaction Date and Description.");
            }

            for (int index = sheet.getFirstRowNum() + 1;
                 index <= sheet.getLastRowNum(); index++) {

                Row excelRow = sheet.getRow(index);
                if (excelRow == null || isBlankRow(excelRow, formatter)) {
                    continue;
                }

                StatementLine line = new StatementLine();
                line.rowNumber = index + 1;
                line.reference = cellText(excelRow, referenceColumn, formatter);
                line.amount = parseAmount(excelRow.getCell(amountColumn), formatter);
                line.date = dateColumn < 0
                        ? null : parseDate(excelRow.getCell(dateColumn), formatter);
                line.description = descriptionColumn < 0
                        ? null : cellText(excelRow, descriptionColumn, formatter);

                if (line.amount == null || line.amount.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new IllegalArgumentException(
                            "Invalid positive amount at Excel row " + line.rowNumber);
                }
                if (line.reference != null && line.reference.length() > 100) {
                    throw new IllegalArgumentException(
                            "Transaction reference exceeds 100 characters at row "
                                    + line.rowNumber);
                }
                if (line.description != null && line.description.length() > 500) {
                    line.description = line.description.substring(0, 500);
                }
                lines.add(line);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read the uploaded Excel file", e);
        }

        if (lines.isEmpty()) {
            throw new IllegalArgumentException("No statement transactions were found");
        }
        return lines;
    }

    private int findColumn(Map<String, Integer> columns, String... candidates) {
        for (String candidate : candidates) {
            Integer index = columns.get(candidate);
            if (index != null) {
                return index;
            }
        }
        return -1;
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
    }

    private String cellText(Row row, int column, DataFormatter formatter) {
        if (column < 0) {
            return null;
        }
        String value = formatter.formatCellValue(row.getCell(column));
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BigDecimal parseAmount(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC
                && !DateUtil.isCellDateFormatted(cell)) {
            return BigDecimal.valueOf(cell.getNumericCellValue()).setScale(2,
                    java.math.RoundingMode.HALF_UP);
        }
        String value = formatter.formatCellValue(cell)
                .replace(",", "").replace("₹", "").trim();
        if (value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value).setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private LocalDate parseDate(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getDateCellValue().toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDate();
        }
        String value = formatter.formatCellValue(cell).trim();
        if (value.isBlank()) {
            return null;
        }
        for (java.time.format.DateTimeFormatter pattern : List.of(
                java.time.format.DateTimeFormatter.ISO_LOCAL_DATE,
                java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"),
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))) {
            try {
                return LocalDate.parse(value, pattern);
            } catch (Exception ignored) {
                // Try next supported date format.
            }
        }
        throw new IllegalArgumentException("Unsupported transaction date: " + value);
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        for (Cell cell : row) {
            if (!formatter.formatCellValue(cell).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private ReconciliationBatch getBatchEntity(Long id) {
        return batchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reconciliation batch not found with id: " + id));
    }

    private ReconciliationRow getRowEntity(Long id) {
        return rowRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reconciliation row not found with id: " + id));
    }

    private void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required for this action");
        }
        if (reason.trim().length() > 500) {
            throw new IllegalArgumentException("Reason cannot exceed 500 characters");
        }
    }

    private void audit(ReconciliationRow row, String action,
                       String reason, String username) {
        ReconciliationAudit audit = new ReconciliationAudit();
        audit.setReconciliationRow(row);
        audit.setAction(action);
        audit.setReason(reason.trim());
        audit.setPerformedBy(username);
        audit.setPerformedAt(LocalDateTime.now());
        auditRepository.save(audit);
    }

    private ReconciliationBatchResponseDTO mapBatch(
            ReconciliationBatch batch, List<ReconciliationRow> rows) {
        ReconciliationBatchResponseDTO dto = new ReconciliationBatchResponseDTO();
        dto.setId(batch.getId());
        dto.setFileName(batch.getFileName());
        dto.setSocietyId(batch.getSociety().getId());
        dto.setSocietyName(batch.getSociety().getSocietyName());
        dto.setImportedBy(batch.getImportedBy());
        dto.setImportedAt(batch.getImportedAt());
        dto.setStatus(batch.getStatus());
        dto.setTotalRows(rows.size());
        dto.setMatchedRows(rows.stream().filter(r ->
                r.getStatus() == ReconciliationRowStatus.MATCHED).count());
        dto.setMismatchRows(rows.stream().filter(r ->
                r.getStatus() == ReconciliationRowStatus.AMOUNT_MISMATCH
                        || r.getStatus() == ReconciliationRowStatus.RECONCILED_WITH_DIFFERENCE).count());
        dto.setUnmatchedRows(rows.stream().filter(r ->
                r.getStatus() == ReconciliationRowStatus.UNMATCHED).count());
        dto.setDuplicateRows(rows.stream().filter(r ->
                r.getStatus() == ReconciliationRowStatus.DUPLICATE).count());
        dto.setCreatedPaymentRows(rows.stream().filter(r ->
                r.getStatus() == ReconciliationRowStatus.PAYMENT_CREATED).count());
        dto.setIgnoredRows(rows.stream().filter(r ->
                r.getStatus() == ReconciliationRowStatus.IGNORED
                        || r.getStatus() == ReconciliationRowStatus.REVERSED).count());
        dto.setRows(rows.stream().map(this::mapRow).toList());
        return dto;
    }

    private ReconciliationRowResponseDTO mapRow(ReconciliationRow row) {
        ReconciliationRowResponseDTO dto = new ReconciliationRowResponseDTO();
        dto.setId(row.getId());
        dto.setRowNumber(row.getRowNumber());
        dto.setTransactionReference(row.getTransactionReference());
        dto.setTransactionDate(row.getTransactionDate());
        dto.setStatementAmount(row.getAmount());
        dto.setDescription(row.getDescription());
        dto.setStatus(row.getStatus());
        dto.setMatchedPaymentId(row.getMatchedPayment() == null
                ? null : row.getMatchedPayment().getId());
        dto.setCreatedPaymentId(row.getCreatedPayment() == null
                ? null : row.getCreatedPayment().getId());
        dto.setMatchedPaymentAmount(row.getMatchedPayment() == null
                ? null : row.getMatchedPayment().getAmountPaid());
        dto.setResolutionReason(row.getResolutionReason());
        dto.setResolvedBy(row.getResolvedBy());
        dto.setResolvedAt(row.getResolvedAt());
        return dto;
    }

    private static class StatementLine {
        private int rowNumber;
        private String reference;
        private LocalDate date;
        private BigDecimal amount;
        private String description;
    }
}
