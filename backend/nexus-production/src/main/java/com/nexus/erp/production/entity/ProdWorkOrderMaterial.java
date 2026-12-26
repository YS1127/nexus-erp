package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("prod_work_order_material")
public class ProdWorkOrderMaterial {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long woId;
    private Long materialItemId;
    private BigDecimal requiredQty;
    private BigDecimal pickedQty;
    private BigDecimal unitCostSnapshot;
    private LocalDateTime createdAt;
}
