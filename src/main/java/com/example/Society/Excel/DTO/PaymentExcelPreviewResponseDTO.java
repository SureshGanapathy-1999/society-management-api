package com.example.Society.Excel.DTO;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter

public class PaymentExcelPreviewResponseDTO {

    private int totalRows;
    private int validRows;
    private int invalidRows;
    private List<PaymentExcelRowDTO> validPayments;
    private List<PaymentExcelRowErrorDTO> errors;

}
