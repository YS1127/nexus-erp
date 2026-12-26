package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class UserSaveRequest {

    @NotNull(message = "deptId is required")
    private Long deptId;

    @NotBlank(message = "username is required")
    private String username;

    /**
     * Required on create; optional on update.
     */
    private String password;

    @NotBlank(message = "realName is required")
    private String realName;

    private String phone;
    private String email;
    private String status = "ACTIVE";
    private List<Long> roleIds;
}
