package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AssignPermissionsRequest(
        @NotNull List<@NotNull Long> permissionIds
) {
}
