package com.example.Society.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReconciliationActionRequestDTO {

    @NotBlank(message = "A reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}
