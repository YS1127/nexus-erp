package com.nexus.erp.sales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sal_return")
public class SalReturn extends BaseEntity {

    private String returnNo;
    private Long soId;
    private Long customerId;
    private Long deptId;
    private Long ownerId;
    private BigDecimal totalAmount;
    private String reason;
    /** DRAFT, PENDING_APPROVAL, APPROVED, REJECTED */
    private String status;
    private Long approvedBy;
    private LocalDateTime approvedAt;
}
