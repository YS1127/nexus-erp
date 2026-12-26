package com.nexus.erp.procurement.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("pur_receipt")
public class PurReceipt extends BaseEntity {

    private String receiptNo;
    private Long poId;
    private Long supplierId;
    private Long deptId;
    private Long ownerId;
    private BigDecimal totalAmount;
    private LocalDateTime receivedAt;
    private String remark;
}
