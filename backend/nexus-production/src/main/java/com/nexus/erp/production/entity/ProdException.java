package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("prod_exception")
public class ProdException {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long woId;
    private Long equipmentId;
    /** INFO, WARN, CRITICAL */
    private String severity;
    private String exceptionType;
    private String description;
    /** OPEN, RESOLVED */
    private String status;
    private Long resolvedBy;
    private LocalDateTime resolvedAt;
    private String resolutionNote;
    private Long createdBy;
    private LocalDateTime createdAt;
}
