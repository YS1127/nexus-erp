package com.nexus.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_stock_txn")
public class InvStockTxn {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private String txnNo;
    private Long itemId;
    private String txnType;
    private BigDecimal qtyDelta;
    private BigDecimal beforeQty;
    private BigDecimal afterQty;
    private BigDecimal unitCostSnapshot;
    private String refType;
    private Long refId;
    private String refNo;
    private String remark;
    private Long createdBy;
    private LocalDateTime createdAt;
}
