package com.example.Society.DTO;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
@Getter
@Setter

public class PaymentAllocationResponseDTO {

    private Long maintenanceId;
    private String billNumber;
    private Integer billMonth;
    private Integer billYear;
    private BigDecimal amountAllocated;
}
