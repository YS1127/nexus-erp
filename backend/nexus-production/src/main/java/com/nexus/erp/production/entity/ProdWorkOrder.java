package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("prod_work_order")
public class ProdWorkOrder extends BaseEntity {

    private String woNo;
    private Long planId;
    private Long parentWoId;
    private Long productItemId;
    private Long bomId;
    private Long workshopId;
    private Long lineId;
    private Long equipmentId;
    private Long deptId;
    private Long ownerId;
    private BigDecimal planQty;
    private BigDecimal qualifiedQty;
    private BigDecimal scrapQty;
    private BigDecimal standardUnitCostSnapshot;
    /** DRAFT, RELEASED, IN_PROGRESS, PAUSED, QC_PENDING, COMPLETED, CANCELLED */
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}
