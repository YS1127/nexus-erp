package com.nexus.erp.procurement.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("pur_order")
public class PurOrder extends BaseEntity {

    private String poNo;
    private Long supplierId;
    private Long deptId;
    private Long ownerId;
    /** MANUAL, MRP */
    private String sourceType;
    private Long sourceRefId;
    private BigDecimal totalAmount;
    /** DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, PARTIAL_RECEIVED, COMPLETED, CANCELLED */
    private String status;
    private LocalDate expectedDate;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String remark;
}
