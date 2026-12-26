package com.nexus.erp.sales.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CustomerSaveRequest {

    @NotBlank(message = "customerCode is required")
    private String customerCode;

    @NotBlank(message = "customerName is required")
    private String customerName;

    private String region;
    private String contactName;
    private String phone;
    private String address;

    @Min(value = 0, message = "creditDays must be >= 0")
    private Integer creditDays = 30;

    private String status = "ACTIVE";
}
