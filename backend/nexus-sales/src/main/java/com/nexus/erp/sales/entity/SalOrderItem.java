package com.nexus.erp.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sal_order_item")
public class SalOrderItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long soId;
    private Long itemId;
    private BigDecimal orderQty;
    private BigDecimal lockedQty;
    private BigDecimal shippedQty;
    private BigDecimal returnedQty;
    private BigDecimal unitPrice;
    private BigDecimal unitCostSnapshot;
    private BigDecimal amount;
    private LocalDateTime createdAt;
}
