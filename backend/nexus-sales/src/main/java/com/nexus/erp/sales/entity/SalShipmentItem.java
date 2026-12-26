package com.nexus.erp.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sal_shipment_item")
public class SalShipmentItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long shipmentId;
    private Long soItemId;
    private Long itemId;
    private BigDecimal shipQty;
    private BigDecimal unitPrice;
    private BigDecimal unitCostSnapshot;
    private BigDecimal amount;
    private LocalDateTime createdAt;
}
