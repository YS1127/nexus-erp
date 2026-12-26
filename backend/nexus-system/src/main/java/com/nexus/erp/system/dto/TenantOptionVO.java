package com.nexus.erp.system.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TenantOptionVO {

    private Long id;
    private String tenantCode;
    private String tenantName;
}
