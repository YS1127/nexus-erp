package com.nexus.erp.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("fin_payment_record")
public class FinPaymentRecord {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private String paymentNo;
    /** RECEIPT, PAYMENT */
    private String direction;
    /** AR, AP */
    private String refType;
    private Long refId;
    private Long counterpartyId;
    private BigDecimal amount;
    /** BANK_TRANSFER, ALIPAY, WECHAT, CASH */
    private String paymentMethod;
    private LocalDateTime paidAt;
    private Long deptId;
    private Long ownerId;
    private String remark;
    private Long createdBy;
    private LocalDateTime createdAt;
}
