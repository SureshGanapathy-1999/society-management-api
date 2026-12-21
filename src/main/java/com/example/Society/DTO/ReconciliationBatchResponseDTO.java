package com.example.Society.DTO;

import com.example.Society.Config.ReconciliationBatchStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class ReconciliationBatchResponseDTO {

    private Long id;
    private String fileName;
    private Long societyId;
    private String societyName;
    private String importedBy;
    private LocalDateTime importedAt;
    private ReconciliationBatchStatus status;
    private int totalRows;
    private long matchedRows;
    private long mismatchRows;
    private long unmatchedRows;
    private long duplicateRows;
    private long createdPaymentRows;
    private long ignoredRows;
    private List<ReconciliationRowResponseDTO> rows;
}
