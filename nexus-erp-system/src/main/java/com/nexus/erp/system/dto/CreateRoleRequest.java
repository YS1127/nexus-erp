package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRoleRequest(
        @NotBlank @Size(max = 50) String roleCode,
        @NotBlank @Size(max = 100) String roleName
) {
}
