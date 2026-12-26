package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TenantSaveRequest {

    @NotBlank(message = "tenantCode is required")
    private String tenantCode;

    @NotBlank(message = "tenantName is required")
    private String tenantName;

    private String status = "ACTIVE";

    private LocalDateTime expiredAt;
}
