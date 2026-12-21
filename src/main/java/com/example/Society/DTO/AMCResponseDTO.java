package com.example.Society.DTO;

import com.example.Society.Config.PaymentFrequency;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class AMCResponseDTO {
    private Long id;
    private Long societyId;
    private String societyName;
    private String vendorName;
    private String serviceName;
    private LocalDate startDate;
    private LocalDate endDate;
    private double amount;
    private PaymentFrequency paymentFrequency;
    private String contactNumber;
    private String notes;
    private Boolean active;
    private LocalDateTime createdAt;
}
