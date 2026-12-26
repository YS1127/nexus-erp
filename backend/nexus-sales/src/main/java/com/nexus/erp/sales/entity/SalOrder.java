package com.nexus.erp.sales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sal_order")
public class SalOrder extends BaseEntity {

    private String soNo;
    private Long customerId;
    private Long deptId;
    private Long ownerId;
    private String regionSnapshot;
    private BigDecimal totalAmount;
    private BigDecimal totalCostSnapshot;
    /** DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, PARTIAL_SHIPPED, SHIPPED, COMPLETED, CANCELLED */
    private String status;
    private LocalDate orderDate;
    private LocalDate dueDate;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String remark;
}
