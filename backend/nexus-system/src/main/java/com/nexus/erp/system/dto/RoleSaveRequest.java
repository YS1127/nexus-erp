package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class RoleSaveRequest {

    @NotBlank(message = "roleCode is required")
    private String roleCode;

    @NotBlank(message = "roleName is required")
    private String roleName;

    @NotBlank(message = "dataScope is required")
    private String dataScope;

    private String status = "ACTIVE";

    private List<Long> permissionIds;
}
