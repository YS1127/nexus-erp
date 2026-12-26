package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DeptSaveRequest {

    private Long parentId = 0L;

    @NotBlank(message = "deptName is required")
    private String deptName;

    private Integer sortOrder = 0;

    private String status = "ACTIVE";
}
