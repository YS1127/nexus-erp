package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class WorkshopSaveRequest {

    @NotBlank(message = "workshopCode is required")
    private String workshopCode;

    @NotBlank(message = "workshopName is required")
    private String workshopName;

    private Long managerId;

    private String status = "ACTIVE";
}
