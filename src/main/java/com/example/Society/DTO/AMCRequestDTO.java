package com.example.Society.DTO;

import com.example.Society.Config.PaymentFrequency;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class AMCRequestDTO {

    @NotNull
    private Long societyId;

    @NotBlank
    @Size(max = 150)
    private String vendorName;

    @NotBlank
    @Size(max = 150)
    private String serviceName;

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate endDate;

    @Positive
    private double amount;

    @NotNull
    private PaymentFrequency paymentFrequency;

    @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Invalid contact number")
    private String contactNumber;

    @Size(max = 1000)
    private String notes;

    private Boolean active;
}
