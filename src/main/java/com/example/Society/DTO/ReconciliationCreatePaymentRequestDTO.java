package com.example.Society.DTO;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReconciliationCreatePaymentRequestDTO {

    @NotNull(message = "Flat ID is required")
    private Long flatId;

    @NotBlank(message = "A verification reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}
