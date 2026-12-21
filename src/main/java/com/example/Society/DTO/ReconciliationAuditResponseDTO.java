package com.example.Society.DTO;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ReconciliationAuditResponseDTO {

    private Long id;
    private Long reconciliationRowId;
    private String action;
    private String reason;
    private String performedBy;
    private LocalDateTime performedAt;
}
