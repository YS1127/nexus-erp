package com.nexus.erp.procurement.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("pur_receipt_item")
public class PurReceiptItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long receiptId;
    private Long poItemId;
    private Long itemId;
    private BigDecimal receiveQty;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private LocalDateTime createdAt;
}
