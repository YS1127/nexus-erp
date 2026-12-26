package com.nexus.erp.system.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class UserVO {

    private Long id;
    private Long tenantId;
    private Long deptId;
    private String username;
    private String realName;
    private String phone;
    private String email;
    private String status;
    private List<Long> roleIds;
    private LocalDateTime createdAt;
}
