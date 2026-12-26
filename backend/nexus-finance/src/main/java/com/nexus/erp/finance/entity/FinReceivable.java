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
@TableName("fin_receivable")
public class FinReceivable extends BaseEntity {

    private String arNo;
    private Long customerId;
    private Long soId;
    private Long shipmentId;
    private Long deptId;
    private Long ownerId;
    private BigDecimal totalAmount;
    private BigDecimal receivedAmount;
    private BigDecimal unpaidAmount;
    private LocalDate dueDate;
    private LocalDateTime lastPaidAt;
    /** UNPAID, PARTIAL_PAID, PAID, CANCELLED */
    private String status;
}
