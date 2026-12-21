package com.example.Society.DTO;

import com.example.Society.Config.PaymentMode;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ExpenseRequestDTO {

    @NotNull
    private Long societyId;

    @NotBlank
    @Size(max = 120)
    private String expenseName;

    @NotBlank
    @Size(max = 80)
    private String category;

    @NotNull
    @Positive
    private Double amount;

    @NotNull
    private LocalDateTime expenseDate;

    @Size(max = 150)
    private String paidTo;

    @Size(max = 1000)
    private String description;

    private PaymentMode paymentMode;
}
