package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("prod_plan")
public class ProdPlan extends BaseEntity {

    private String planNo;
    private Long salesOrderId;
    private Long deptId;
    private Long ownerId;
    private LocalDate startDate;
    private LocalDate dueDate;
    /** DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, RELEASED, COMPLETED, CANCELLED */
    private String status;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String remark;
}
