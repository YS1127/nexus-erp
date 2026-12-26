package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("prod_bom_item")
public class ProdBomItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long bomId;
    private Long materialItemId;
    private BigDecimal qtyPerUnit;
    private BigDecimal scrapRate;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
