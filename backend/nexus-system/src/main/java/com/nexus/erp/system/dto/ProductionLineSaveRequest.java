package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProductionLineSaveRequest {

    @NotNull(message = "workshopId is required")
    private Long workshopId;

    @NotBlank(message = "lineCode is required")
    private String lineCode;

    @NotBlank(message = "lineName is required")
    private String lineName;

    private String status = "ACTIVE";
}
