package com.nexus.erp.production.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ExceptionReportRequest {

    private Long equipmentId;
    /** INFO, WARN, CRITICAL */
    private String severity = "WARN";

    @NotBlank(message = "exceptionType is required")
    private String exceptionType;

    private String description;
    private boolean pauseWorkOrder = true;
}
