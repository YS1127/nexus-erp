package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("prod_qc_record")
public class ProdQcRecord {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private String qcNo;
    private Long woId;
    private Long inspectorId;
    private BigDecimal inspectedQty;
    private BigDecimal qualifiedQty;
    private BigDecimal scrapQty;
    private String defectReason;
    private LocalDateTime inspectedAt;
    private LocalDateTime createdAt;
}
