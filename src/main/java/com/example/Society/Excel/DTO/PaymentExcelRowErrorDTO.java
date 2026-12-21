package com.example.Society.Excel.DTO;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter


public class PaymentExcelRowErrorDTO {

    private int rowNumber;
    private String flatNumber;
    private String errorMessage;
}
