package com.nexus.erp.procurement.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SupplierSaveRequest {

    @NotBlank(message = "supplierCode is required")
    private String supplierCode;

    @NotBlank(message = "supplierName is required")
    private String supplierName;

    private String contactName;
    private String phone;
    private String address;

    @Min(value = 0, message = "paymentTermsDays must be >= 0")
    private Integer paymentTermsDays = 30;

    private String status = "ACTIVE";
}
