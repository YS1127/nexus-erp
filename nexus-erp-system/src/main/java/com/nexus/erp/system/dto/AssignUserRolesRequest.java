package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AssignUserRolesRequest(
        @NotNull List<@NotNull Long> roleIds
) {
}
