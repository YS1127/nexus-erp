package com.nexus.erp.finance.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fin_payable")
public class FinPayable extends BaseEntity {

    private String apNo;
    private Long supplierId;
    private Long poId;
    private Long receiptId;
    private Long deptId;
    private Long ownerId;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal unpaidAmount;
    private LocalDate dueDate;
    private LocalDateTime lastPaidAt;
    /** UNPAID, PARTIAL_PAID, PAID, CANCELLED */
    private String status;
}
