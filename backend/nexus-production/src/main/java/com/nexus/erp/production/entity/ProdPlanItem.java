package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("prod_plan_item")
public class ProdPlanItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long planId;
    private Long productItemId;
    private BigDecimal planQty;
    private BigDecimal completedQty;
    private LocalDateTime createdAt;
}
